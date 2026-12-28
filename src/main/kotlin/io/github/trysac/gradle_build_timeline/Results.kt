package io.github.trysac.gradle_build_timeline

/**
 * A time interval.
 *
 * @property startMs start in milliseconds
 * @property endMs end in milliseconds
 */
public data class Interval(
    val startMs: Long,
    val endMs: Long,
)

/**
 * Result of [parallelism].
 *
 * @property average time-weighted average number of running tasks over the build
 * @property maxConcurrent largest number of tasks that ran at the same time
 * @property singleTaskIntervals intervals where exactly one task ran
 */
public data class ParallelismResult(
    val average: Double,
    val maxConcurrent: Int,
    val singleTaskIntervals: List<Interval>,
)

/**
 * Time that would be saved if a task took 0 ms.
 *
 * @property path task path
 * @property savedMs saved milliseconds in the replayed schedule, never negative
 */
public data class Bottleneck(
    val path: String,
    val savedMs: Long,
)

/**
 * A task that became slower.
 *
 * @property path task path
 * @property beforeMs run time before
 * @property afterMs run time after
 */
public data class SlowerTask(
    val path: String,
    val beforeMs: Long,
    val afterMs: Long,
) {
    /** Added run time in milliseconds. */
    val deltaMs: Long get() = afterMs - beforeMs
}

/**
 * Result of [compare].
 *
 * @property slower tasks that became slower by more than the threshold, largest delta first
 * @property added paths of tasks that exist only in the second timeline
 */
public data class Comparison(
    val slower: List<SlowerTask>,
    val added: List<String>,
)
