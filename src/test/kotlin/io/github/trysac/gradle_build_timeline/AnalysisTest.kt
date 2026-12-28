package io.github.trysac.gradle_build_timeline

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

/** Tests of the timeline analysis. */
class AnalysisTest {
    @Test
    fun `critical path follows the longest dependent chain`() {
        val t = timelineOf(task(":A", 0, 3000), task(":B", 3000, 8000, ":A"), task(":C", 0, 7000))
        assertEquals(listOf(":A", ":B"), criticalPath(t))
        assertEquals(8000L, criticalPathMs(t))
    }

    @Test
    fun `critical path of an empty timeline is empty`() {
        assertTrue(criticalPath(BuildTimeline(emptyList())).isEmpty())
    }

    @Test
    fun `critical path rejects a cycle`() {
        val t = timelineOf(task(":A", 0, 1, ":B"), task(":B", 0, 1, ":A"))
        assertEquals("cycle", assertThrows<TimelineException> { criticalPath(t) }.code)
        assertEquals("cycle", assertThrows<TimelineException> { bottlenecks(t) }.code)
        val self = timelineOf(task(":S", 0, 1, ":S"))
        assertThrows<TimelineException> { criticalPath(self) }
    }

    @Test
    fun `critical path ignores unknown dependencies and breaks ties by name`() {
        val t =
            timelineOf(
                task(":Y", 0, 10),
                task(":X", 0, 10),
                task(":Z", 10, 20, ":Y", ":X", ":missing", ":X"),
            )
        assertEquals(listOf(":X", ":Z"), criticalPath(t))
    }

    @Test
    fun `parallelism finds the single task intervals`() {
        val t = timelineOf(task(":A", 0, 10), task(":B", 5, 15))
        val p = parallelism(t)
        assertEquals(listOf(Interval(0, 5), Interval(10, 15)), p.singleTaskIntervals)
        assertEquals(2, p.maxConcurrent)
        assertEquals(20.0 / 15.0, p.average, 1e-9)
    }

    @Test
    fun `parallelism joins neighbouring single task intervals`() {
        val p = parallelism(timelineOf(task(":A", 0, 5), task(":B", 5, 10), task(":Z", 12, 12)))
        assertEquals(listOf(Interval(0, 10)), p.singleTaskIntervals)
        assertEquals(1, p.maxConcurrent)
    }

    @Test
    fun `parallelism skips idle gaps and handles empty input`() {
        val gap = parallelism(timelineOf(task(":A", 0, 5), task(":B", 8, 10)))
        assertEquals(listOf(Interval(0, 5), Interval(8, 10)), gap.singleTaskIntervals)
        val empty = parallelism(BuildTimeline(emptyList()))
        assertEquals(0.0, empty.average)
        assertEquals(0, empty.maxConcurrent)
    }

    @Test
    fun `bottlenecks are ordered by time saved`() {
        val chain = bottlenecks(timelineOf(task(":A", 0, 2000), task(":B", 2000, 3000, ":A")))
        assertEquals(listOf(Bottleneck(":A", 2000), Bottleneck(":B", 1000)), chain)
        val t = timelineOf(task(":A", 0, 3000), task(":B", 3000, 8000, ":A"), task(":C", 0, 7000))
        val result = bottlenecks(t)
        assertEquals(listOf(Bottleneck(":A", 1000), Bottleneck(":B", 1000), Bottleneck(":C", 0)), result)
    }

    @Test
    fun `bottlenecks limit the candidates and validate the argument`() {
        val t = timelineOf(task(":A", 0, 3000), task(":B", 3000, 8000, ":A"), task(":C", 0, 7000))
        assertEquals(1, bottlenecks(t, 1).size)
        assertEquals("invalid_argument", assertThrows<TimelineException> { bottlenecks(t, 0) }.code)
        assertTrue(bottlenecks(BuildTimeline(emptyList())).isEmpty())
    }

    @Test
    fun `compare returns slower and new tasks`() {
        val before = timelineOf(task(":A", 0, 1000), task(":B", 0, 1000), task(":D", 0, 10))
        val after =
            timelineOf(task(":A", 0, 1600), task(":B", 0, 1100), task(":C", 0, 50), task(":D", 0, 5))
        val result = compare(before, after, 200)
        assertEquals(listOf(SlowerTask(":A", 1000, 1600)), result.slower)
        assertEquals(600L, result.slower[0].deltaMs)
        assertEquals(listOf(":C"), result.added)
        assertEquals(listOf(":A", ":B"), compare(before, after).slower.map { it.path })
    }

    @Test
    fun `compare rejects a negative threshold`() {
        val t = BuildTimeline(emptyList())
        assertEquals("invalid_argument", assertThrows<TimelineException> { compare(t, t, -1) }.code)
    }
}
