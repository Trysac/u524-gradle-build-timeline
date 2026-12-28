package io.github.trysac.gradle_build_timeline

import net.jqwik.api.ForAll
import net.jqwik.api.Property
import net.jqwik.api.constraints.IntRange
import net.jqwik.api.constraints.Size
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue

/** Property tests of the timeline analysis. */
class AnalysisPropertiesTest {
    private fun build(seeds: List<Int>): BuildTimeline {
        val tasks = ArrayList<TaskRecord>()
        seeds.forEachIndexed { i, raw ->
            val seed = raw and Int.MAX_VALUE
            val start = (seed % 50) * 10L
            val end = start + (seed / 50 % 20) + 1
            val deps =
                tasks
                    .filterIndexed { j, other -> other.endMs <= start && ((seed shr (j % 20)) and 1) == 1 }
                    .map { it.path }
            tasks.add(TaskRecord(":t$i", start, end, Outcome.EXECUTED, "T", deps))
        }
        return BuildTimeline(tasks)
    }

    @Property
    fun criticalPathBounds(
        @ForAll @Size(max = 25) seeds: List<
            @IntRange(min = 0, max = 1_000_000)
            Int,
        >,
    ) {
        val t = build(seeds)
        val total = criticalPathMs(t)
        assertTrue(total <= t.durationMs)
        assertTrue(total >= (t.tasks.maxOfOrNull { it.durationMs } ?: 0L))
    }

    @Property
    fun criticalPathMatchesBruteForce(
        @ForAll @Size(max = 25) seeds: List<
            @IntRange(min = 0, max = 1_000_000)
            Int,
        >,
    ) {
        val t = build(seeds)
        val memo = HashMap<String, Long>()

        fun longest(task: TaskRecord): Long =
            memo.getOrPut(task.path) {
                task.durationMs + (task.dependsOn.maxOfOrNull { longest(t.byPath.getValue(it)) } ?: 0L)
            }
        assertEquals(t.tasks.maxOfOrNull { longest(it) } ?: 0L, criticalPathMs(t))
    }

    @Property
    fun bottleneckSavingsFitTheBuild(
        @ForAll @Size(max = 15) seeds: List<
            @IntRange(min = 0, max = 1_000_000)
            Int,
        >,
    ) {
        val t = build(seeds)
        val list = bottlenecks(t)
        assertTrue(list.all { it.savedMs >= 0 })
        assertEquals(list.sortedByDescending { it.savedMs }.map { it.savedMs }, list.map { it.savedMs })
    }
}
