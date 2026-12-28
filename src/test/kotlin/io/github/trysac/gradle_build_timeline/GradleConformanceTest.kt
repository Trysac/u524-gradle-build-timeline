package io.github.trysac.gradle_build_timeline

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.TimeUnit

/** Runs the init script in a real Gradle build; CI only. */
@Tag("conformance")
class GradleConformanceTest {
    @Test
    fun `init script records the tasks of a real build`(
        @TempDir dir: Path,
    ) {
        val launcher = Path.of("scripts", "Gradle.java").toAbsolutePath()
        assertTrue(Files.exists(launcher), "scripts/Gradle.java is missing")
        val script = dir.resolve("build-timeline.init.gradle")
        Files.writeString(script, initScript())
        val project = Files.createDirectory(dir.resolve("project"))
        Files.writeString(project.resolve("settings.gradle"), "rootProject.name = 'timeline-demo'\n")
        Files.writeString(
            project.resolve("build.gradle"),
            "tasks.register('first') { doLast { } }\n" +
                "tasks.register('second') { dependsOn 'first'; doLast { } }\n",
        )
        val result = dir.resolve("timeline.jsonl")
        val java = Path.of(System.getProperty("java.home"), "bin", "java").toString()
        val command =
            listOf(
                java,
                launcher.toString(),
                "--offline",
                "--init-script",
                script.toString(),
                "-p",
                project.toString(),
                "-PbuildTimeline.output=$result",
                "second",
            )
        val process =
            ProcessBuilder(command)
                .directory(launcher.parent.parent.toFile())
                .redirectErrorStream(true)
                .start()
        val output = process.inputStream.readBytes().decodeToString()
        assertTrue(process.waitFor(600, TimeUnit.SECONDS))
        assertEquals(0, process.exitValue(), output)
        val timeline = TimelineReader.read(result)
        assertTrue(timeline.byPath.keys.containsAll(listOf(":first", ":second")), output)
        assertTrue(":first" in timeline.byPath.getValue(":second").dependsOn)
    }
}
