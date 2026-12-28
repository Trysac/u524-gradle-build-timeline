package io.github.trysac.gradle_build_timeline

import java.util.TreeMap

private const val DEFAULT_CANDIDATES = 50

/**
 * The chain of dependent tasks with the largest total run time, first task first.
 *
 * Ties are broken by the smaller task path. Dependencies on unknown tasks are ignored.
 *
 * @throws TimelineException with code `cycle` when the dependencies contain a cycle
 */
public fun criticalPath(timeline: BuildTimeline): List<String> {
    val best = HashMap<String, Long>()
    val previous = HashMap<String, String>()
    for (task in topologicalOrder(timeline)) {
        val byBest = compareBy<String> { best.getValue(it) }.thenByDescending { it }
        val pred = presentDeps(timeline, task).maxWithOrNull(byBest)
        best[task.path] = task.durationMs + (pred?.let { best.getValue(it) } ?: 0L)
        if (pred != null) {
            previous[task.path] = pred
        }
    }
    val byTotal = compareBy<Map.Entry<String, Long>> { it.value }.thenByDescending { it.key }
    val last = best.entries.maxWithOrNull(byTotal)?.key
    return generateSequence(last) { previous[it] }.toList().reversed()
}

/** Total run time of the [criticalPath] in milliseconds. */
public fun criticalPathMs(timeline: BuildTimeline): Long =
    criticalPath(timeline).sumOf { timeline.byPath.getValue(it).durationMs }

/**
 * Average number of running tasks over the build and the intervals where only one task ran.
 *
 * Tasks that took 0 ms are ignored. Neighbouring single task intervals are joined.
 */
public fun parallelism(timeline: BuildTimeline): ParallelismResult {
    val events = TreeMap<Long, Int>()
    var busyMs = 0L
    for (task in timeline.tasks.filter { it.durationMs > 0 }) {
        events.merge(task.startMs, 1) { a, b -> a + b }
        events.merge(task.endMs, -1) { a, b -> a + b }
        busyMs += task.durationMs
    }
    val singles = ArrayList<Interval>()
    var active = 0
    var peak = 0
    var previous = 0L
    for ((time, delta) in events) {
        if (active == 1) {
            val last = singles.lastOrNull()
            if (last != null && last.endMs == previous) {
                singles[singles.size - 1] = Interval(last.startMs, time)
            } else {
                singles.add(Interval(previous, time))
            }
        }
        active += delta
        peak = maxOf(peak, active)
        previous = time
    }
    val span = timeline.durationMs
    return ParallelismResult(if (span > 0) busyMs.toDouble() / span else 0.0, peak, singles)
}

/**
 * Tasks by the time that would be saved if each took 0 ms, largest saving first.
 *
 * The schedule is replayed with the observed worker count (the largest number of tasks that ran
 * together) and the observed dependencies, once as observed and once per candidate. Only the
 * [maxCandidates] longest tasks are tried.
 *
 * @throws TimelineException with code `invalid_argument` when [maxCandidates] is below 1, or `cycle`
 */
public fun bottlenecks(
    timeline: BuildTimeline,
    maxCandidates: Int = DEFAULT_CANDIDATES,
): List<Bottleneck> {
    if (maxCandidates < 1) {
        throw TimelineException("invalid_argument", "maxCandidates must be positive")
    }
    val tasks = timeline.tasks.sortedWith(compareBy<TaskRecord>({ it.startMs }, { it.path }))
    val index = tasks.withIndex().associate { it.value.path to it.index }
    val deps = tasks.map { t -> presentDeps(timeline, t).map { index.getValue(it) }.toIntArray() }
    val durations = LongArray(tasks.size) { tasks[it].durationMs }
    val workers = maxOf(1, parallelism(timeline).maxConcurrent)
    val base = makespan(deps, durations, workers)
    val candidates = tasks.indices.sortedByDescending { durations[it] }.take(maxCandidates)
    return candidates
        .map { i ->
            val trial = durations.copyOf()
            trial[i] = 0L
            Bottleneck(tasks[i].path, maxOf(0L, base - makespan(deps, trial, workers)))
        }.sortedWith(compareByDescending<Bottleneck> { it.savedMs }.thenBy { it.path })
}

/**
 * Tasks that became slower by more than [thresholdMs] and tasks that are new in [after].
 *
 * @throws TimelineException with code `invalid_argument` when [thresholdMs] is negative
 */
public fun compare(
    before: BuildTimeline,
    after: BuildTimeline,
    thresholdMs: Long = 0L,
): Comparison {
    if (thresholdMs < 0) {
        throw TimelineException("invalid_argument", "thresholdMs must not be negative")
    }
    val slower =
        after.tasks
            .mapNotNull { task ->
                before.byPath[task.path]?.let { SlowerTask(task.path, it.durationMs, task.durationMs) }
            }.filter { it.deltaMs > thresholdMs }
            .sortedWith(compareByDescending<SlowerTask> { it.deltaMs }.thenBy { it.path })
    val added =
        after.tasks
            .map { it.path }
            .filter { it !in before.byPath }
            .sorted()
    return Comparison(slower, added)
}
