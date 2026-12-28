package io.github.trysac.gradle_build_timeline

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import java.nio.file.Files
import java.nio.file.Path

/** Tests of the timeline reader and its JSON parser. */
class TimelineReaderTest {
    @Test
    fun `parses one line per task`() {
        val text =
            listOf(
                jsonLine(":a", 0, 1000),
                jsonLine(":b", 1000, 2500, "FROM_CACHE", listOf(":a")),
            ).joinToString("\n", postfix = "\n")
        val t = TimelineReader.parse(text)
        assertEquals(2, t.tasks.size)
        assertEquals(Outcome.FROM_CACHE, t.tasks[1].outcome)
        assertEquals(listOf(":a"), t.tasks[1].dependsOn)
        assertEquals("T", t.tasks[1].type)
        assertTrue(t.warnings.isEmpty())
    }

    @Test
    fun `ignores a cut last line and reports it`() {
        val text = jsonLine(":a", 0, 10) + "\n" + """{"path":":b","startMs":10,"endMs"""
        val t = TimelineReader.parse(text)
        assertEquals(1, t.tasks.size)
        assertEquals(listOf("line 2 is incomplete and was ignored"), t.warnings)
    }

    @Test
    fun `blank text gives an empty timeline`() {
        assertTrue(TimelineReader.parse("\n  \r\n").tasks.isEmpty())
    }

    @Test
    fun `handles windows line endings`() {
        val t = TimelineReader.parse(jsonLine(":a", 0, 1) + "\r\n" + jsonLine(":b", 1, 2) + "\r\n")
        assertEquals(2, t.tasks.size)
    }

    @Test
    fun `decodes string escapes`() {
        val line =
            """{"path":":a\u0062\n","startMs":0,"endMs":1,"outcome":"EXECUTED",""" +
                """"type":"x\/y\"\\\b\f\r\t\u00e9"}"""
        val t = TimelineReader.parse(line)
        assertEquals(":ab\n", t.tasks[0].path)
        assertEquals("x/y\"\\\b\u000C\r\t\u00e9", t.tasks[0].type)
    }

    @Test
    fun `accepts exponent numbers and unknown fields`() {
        val line = """{"path":":n","startMs":1e3,"endMs":2000.0,"outcome":"SKIPPED","x":{"k":[true,false,null]}}"""
        val t = TimelineReader.parse(line)
        assertEquals(1000L, t.tasks[0].startMs)
        assertEquals(2000L, t.tasks[0].endMs)
        assertTrue(t.tasks[0].dependsOn.isEmpty())
    }

    @ParameterizedTest
    @ValueSource(
        strings = [
            "[1]",
            """{"path":":a","startMs":5,"endMs":1,"outcome":"EXECUTED"}""",
            """{"path":":a","startMs":1,"endMs":5,"outcome":"WHAT"}""",
            """{"path":"","startMs":1,"endMs":5,"outcome":"EXECUTED"}""",
            """{"path":":a","startMs":"1","endMs":5,"outcome":"EXECUTED"}""",
            """{"path":":a","startMs":1,"endMs":5}""",
            """{"path":":a","startMs":1,"endMs":5,"outcome":"EXECUTED","type":3}""",
            """{"path":":a","startMs":1,"endMs":5,"outcome":"EXECUTED","dependsOn":[1]}""",
            """{"path":":a","startMs":1,"endMs":5,"outcome":"EXECUTED","dependsOn":"x"}""",
            """{"a":tru}""",
            """{"a":1} x""",
            """{"a":"\q"}""",
            """{"a":"\u12G4"}""",
            """{"a":"\u12"}""",
            """{"a":"\"""",
            """{"a":[1,}""",
            """{a:1}""",
            """{"a":"x""",
            """{"a":-}""",
            """{"a":#}""",
            "{\"a\":",
        ],
    )
    fun `rejects a bad line that is not the last`(bad: String) {
        val text = bad + "\n" + jsonLine(":ok", 0, 1) + "\n"
        val error = assertThrows<TimelineException> { TimelineReader.parse(text) }
        assertTrue(error.message!!.startsWith("line 1: "))
    }

    @Test
    fun `error codes tell the problem`() {
        val good = jsonLine(":ok", 0, 1)
        assertEquals("invalid_json", assertThrows<TimelineException> { TimelineReader.parse("{x\n$good") }.code)
        assertEquals("invalid_line", assertThrows<TimelineException> { TimelineReader.parse("[]\n$good") }.code)
    }

    @Test
    fun `rejects nesting that is too deep`() {
        val deep = "[".repeat(40) + "]".repeat(40)
        val error = assertThrows<TimelineException> { TimelineReader.parse(deep + "\n" + jsonLine(":a", 0, 1)) }
        assertEquals("invalid_json", error.code)
    }

    @Test
    fun `rejects a line that is too long`() {
        val long = "x".repeat(TimelineReader.MAX_LINE_CHARS + 1)
        val error = assertThrows<TimelineException> { TimelineReader.parse(long + "\n" + jsonLine(":a", 0, 1)) }
        assertEquals("line_too_long", error.code)
    }

    @Test
    fun `rejects duplicated tasks`() {
        val text = jsonLine(":a", 0, 1) + "\n" + jsonLine(":a", 1, 2)
        assertEquals("duplicate_task", assertThrows<TimelineException> { TimelineReader.parse(text) }.code)
    }

    @Test
    fun `reads a file`(
        @TempDir dir: Path,
    ) {
        val file = dir.resolve("timeline.jsonl")
        Files.writeString(file, jsonLine(":a", 0, 5) + "\n")
        assertEquals(1, TimelineReader.read(file).tasks.size)
    }

    @Test
    fun `reports unreadable files`(
        @TempDir dir: Path,
    ) {
        assertEquals("io_error", assertThrows<TimelineException> { TimelineReader.read(dir.resolve("none")) }.code)
        assertEquals("io_error", assertThrows<TimelineException> { TimelineReader.read(dir) }.code)
        val binary = dir.resolve("bin.jsonl")
        Files.write(binary, byteArrayOf(-1, -2, -3))
        assertEquals("io_error", assertThrows<TimelineException> { TimelineReader.read(binary) }.code)
    }
}
