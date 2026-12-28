package io.github.trysac.gradle_build_timeline

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

/** Tests of the data model. */
class ModelTest {
    @Test
    fun `task knows its duration`() {
        assertEquals(5L, task(":a", 10, 15).durationMs)
    }

    @Test
    fun `rejects invalid tasks`() {
        assertEquals("invalid_task", assertThrows<TimelineException> { task(":a", 10, 5) }.code)
        assertThrows<TimelineException> { task("", 1, 2) }
        assertThrows<TimelineException> { TaskRecord("x".repeat(5000), 1, 2, Outcome.EXECUTED) }
        val deps = List(10_001) { "d$it" }
        assertThrows<TimelineException> { TaskRecord(":a", 1, 2, Outcome.EXECUTED, "", deps) }
    }

    @Test
    fun `rejects duplicate paths`() {
        val error = assertThrows<TimelineException> { timelineOf(task(":a", 0, 1), task(":a", 1, 2)) }
        assertEquals("duplicate_task", error.code)
    }

    @Test
    fun `rejects too many tasks`() {
        val tasks = List(BuildTimeline.MAX_TASKS + 1) { TaskRecord(":t$it", 0, 1, Outcome.EXECUTED) }
        assertEquals("too_many_tasks", assertThrows<TimelineException> { BuildTimeline(tasks) }.code)
    }

    @Test
    fun `timeline bounds and counts`() {
        val t =
            timelineOf(
                task(":a", 100, 200),
                task(":b", 150, 400, outcome = Outcome.FROM_CACHE),
                task(":c", 150, 160, outcome = Outcome.FROM_CACHE),
            )
        assertEquals(100L, t.startMs)
        assertEquals(400L, t.endMs)
        assertEquals(300L, t.durationMs)
        val counts = t.outcomeCounts()
        assertEquals(2, counts[Outcome.FROM_CACHE])
        assertEquals(1, counts[Outcome.EXECUTED])
        assertEquals(0, counts[Outcome.FAILED])
        assertEquals(Outcome.entries.size, counts.size)
    }

    @Test
    fun `empty timeline has zero length`() {
        val t = BuildTimeline(emptyList())
        assertEquals(0L, t.durationMs)
        assertTrue(t.warnings.isEmpty())
    }

    @Test
    fun `every outcome has its own colour and label`() {
        assertEquals(
            6,
            Outcome.entries
                .map { it.colour }
                .toSet()
                .size,
        )
        assertEquals(
            6,
            Outcome.entries
                .map { it.label }
                .toSet()
                .size,
        )
    }

    @Test
    fun `error message is limited`() {
        assertEquals(200, TimelineException("x", "m".repeat(900)).message?.length)
    }
}
