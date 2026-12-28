package io.github.trysac.gradle_build_timeline

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.ByteArrayOutputStream
import java.io.PrintStream
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.TimeUnit

/** Tests of the command line, in process and as a separate process. */
class CliTest {
    private val outBytes = ByteArrayOutputStream()
    private val errBytes = ByteArrayOutputStream()
    private val out = PrintStream(outBytes, true, "UTF-8")
    private val err = PrintStream(errBytes, true, "UTF-8")

    private fun write(
        dir: Path,
        endMs: Long,
    ) {
        val lines = listOf(jsonLine(":a", 0, 1000), jsonLine(":b", 1000, endMs, deps = listOf(":a")))
        Files.writeString(dir.resolve("timeline.jsonl"), lines.joinToString("\n", postfix = "\n"))
    }

    @Test
    fun `report writes the html and returns 0`(
        @TempDir dir: Path,
    ) {
        write(dir, 5000)
        val code = run(arrayOf("report", "timeline.jsonl", "-o", "report.html"), out, err, dir)
        assertEquals(0, code)
        assertTrue(Files.readString(dir.resolve("report.html")).contains("<h1>"))
        assertTrue(outBytes.toString("UTF-8").contains("wrote report.html: 2 tasks"))
    }

    @Test
    fun `fail over returns 1 when the build took longer`(
        @TempDir dir: Path,
    ) {
        write(dir, 660_000)
        val args = arrayOf("report", "timeline.jsonl", "-o", "report.html", "--fail-over", "10m")
        assertEquals(1, run(args, out, err, dir))
        assertTrue(errBytes.toString("UTF-8").contains("over the limit"))
        assertTrue(Files.exists(dir.resolve("report.html")))
    }

    @Test
    fun `fail over returns 0 when the build was fast enough`(
        @TempDir dir: Path,
    ) {
        write(dir, 660_000)
        for (limit in listOf("11m", "660s", "660000ms", "1h")) {
            val args = arrayOf("report", "timeline.jsonl", "-o", "report.html", "--fail-over", limit)
            assertEquals(0, run(args, out, err, dir), limit)
        }
    }

    @Test
    fun `reports a warning for a cut line`(
        @TempDir dir: Path,
    ) {
        Files.writeString(dir.resolve("timeline.jsonl"), jsonLine(":a", 0, 5) + "\n{\"path\"")
        assertEquals(0, run(arrayOf("report", "timeline.jsonl", "-o", "report.html"), out, err, dir))
        assertTrue(errBytes.toString("UTF-8").contains("warning: line 2"))
    }

    @Test
    fun `critical path command lists the tasks`(
        @TempDir dir: Path,
    ) {
        write(dir, 5000)
        assertEquals(0, run(arrayOf("critical-path", "timeline.jsonl"), out, err, dir))
        assertEquals(":a\n:b", outBytes.toString("UTF-8").trim().replace("\r", ""))
    }

    @Test
    fun `init script command prints the script`(
        @TempDir dir: Path,
    ) {
        assertEquals(0, run(arrayOf("init-script"), out, err, dir))
        assertEquals(initScript(), outBytes.toString("UTF-8"))
    }

    @Test
    fun `bad usage and bad files return 2`(
        @TempDir dir: Path,
    ) {
        val bad =
            listOf(
                emptyArray(),
                arrayOf("nope"),
                arrayOf("report"),
                arrayOf("report", "a.jsonl"),
                arrayOf("report", "a.jsonl", "-o"),
                arrayOf("report", "-x"),
                arrayOf("report", "a", "b", "-o", "c"),
                arrayOf("report", "a.jsonl", "-o", "r.html", "--fail-over", "10x"),
                arrayOf("report", "a.jsonl", "-o", "r.html", "--fail-over"),
                arrayOf("report", "missing.jsonl", "-o", "r.html"),
                arrayOf("critical-path"),
                arrayOf("critical-path", "missing.jsonl"),
            )
        for (args in bad) {
            assertEquals(2, run(args, out, err, dir), args.joinToString(" "))
        }
        assertTrue(errBytes.toString("UTF-8").contains("error [usage]"))
    }

    @Test
    fun `separate process returns the exit code and prints the result`(
        @TempDir dir: Path,
    ) {
        write(dir, 660_000)
        val java = Path.of(System.getProperty("java.home"), "bin", "java").toString()
        val command =
            listOf(
                java,
                "-cp",
                System.getProperty("java.class.path"),
                "io.github.trysac.gradle_build_timeline.MainKt",
                "report",
                "timeline.jsonl",
                "-o",
                "report.html",
                "--fail-over",
                "10m",
            )
        val process = ProcessBuilder(command).directory(dir.toFile()).redirectErrorStream(true).start()
        val output = process.inputStream.readBytes().decodeToString()
        assertTrue(process.waitFor(120, TimeUnit.SECONDS))
        assertEquals(1, process.exitValue())
        assertTrue(output.contains("wrote report.html: 2 tasks"))
        assertTrue(output.contains("over the limit"))
        assertTrue(Files.exists(dir.resolve("report.html")))
    }
}
