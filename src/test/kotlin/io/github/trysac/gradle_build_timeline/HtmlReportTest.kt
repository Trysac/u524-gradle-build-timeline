package io.github.trysac.gradle_build_timeline

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path

/** Tests of the HTML report. */
class HtmlReportTest {
    private val all =
        Outcome.entries.mapIndexed { i, outcome ->
            task(":t$i", i * 100L, i * 100L + 150, outcome = outcome)
        }

    @Test
    fun `escapes task names`() {
        val html = HtmlReport.render(timelineOf(task("<img>", 0, 10)))
        assertFalse(html.contains("<img>"))
        assertTrue(html.contains("&lt;img&gt;"))
    }

    @Test
    fun `escapes the title and warnings`() {
        val t = BuildTimeline(listOf(task(":a", 0, 1)), listOf("<b>cut</b>"))
        val html = HtmlReport.render(t, title = "<x>")
        assertFalse(html.contains("<x>"))
        assertFalse(html.contains("<b>"))
        assertTrue(html.contains("&lt;b&gt;cut"))
    }

    @Test
    fun `has no scripts and no other hosts`() {
        val html = HtmlReport.render(BuildTimeline(all))
        assertFalse(html.contains("<script", ignoreCase = true))
        assertFalse(html.contains("http:", ignoreCase = true))
        assertFalse(html.contains("https:", ignoreCase = true))
        assertFalse(html.contains("src=", ignoreCase = true))
        assertTrue(html.contains("default-src 'none'"))
    }

    @Test
    fun `shows every outcome with its colour and label`() {
        val html = HtmlReport.render(BuildTimeline(all))
        Outcome.entries.forEach {
            assertTrue(html.contains(it.colour), it.name)
            assertTrue(html.contains(it.label), it.name)
        }
    }

    @Test
    fun `marks the critical path and lists bottlenecks`() {
        val t = timelineOf(task(":A", 0, 3000), task(":B", 3000, 8000, ":A"), task(":C", 0, 7000))
        val html = HtmlReport.render(t)
        assertTrue(html.contains("critical path"))
        assertTrue(html.contains("Critical path: 8000 ms"))
        assertTrue(html.contains("Saved if 0 ms"))
    }

    @Test
    fun `limits the number of rows`() {
        val many = List(2005) { TaskRecord(":t$it", it.toLong(), it + 1L, Outcome.EXECUTED) }
        val html = HtmlReport.render(BuildTimeline(many))
        assertTrue(html.contains("Showing the first 2000 tasks."))
    }

    @Test
    fun `writes one file`(
        @TempDir dir: Path,
    ) {
        val file = dir.resolve("report.html")
        val html = HtmlReport.render(BuildTimeline(all), file)
        assertEquals(html, Files.readString(file))
        val error =
            assertThrows<TimelineException> { HtmlReport.render(BuildTimeline(all), dir.resolve("no/dir.html")) }
        assertEquals("io_error", error.code)
    }

    @Test
    fun `renders an empty timeline`() {
        assertTrue(HtmlReport.render(BuildTimeline(emptyList())).contains("Tasks: 0"))
    }
}
