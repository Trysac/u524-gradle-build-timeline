package io.github.trysac.gradle_build_timeline

import java.util.PriorityQueue

/**
 * Replays a schedule: tasks start in index order as soon as their dependencies are done and one of
 * [workers] is free. Returns the finish time of the last task; throws `cycle` on a cycle.
 */
internal fun makespan(
    deps: List<IntArray>,
    durations: LongArray,
    workers: Int,
): Long {
    val count = durations.size
    val pending = IntArray(count) { deps[it].size }
    val dependents = List(count) { ArrayList<Int>() }
    for (i in 0 until count) {
        deps[i].forEach { dependents[it].add(i) }
    }
    val ready = PriorityQueue<Int>()
    for (i in 0 until count) {
        if (pending[i] == 0) {
            ready.add(i)
        }
    }
    val running = PriorityQueue<LongArray>(compareBy<LongArray>({ it[0] }, { it[1] }))
    var now = 0L
    var finished = 0
    while (finished < count) {
        while (running.size < workers && ready.isNotEmpty()) {
            val next = ready.poll()
            running.add(longArrayOf(now + durations[next], next.toLong()))
        }
        val done = running.poll() ?: throw TimelineException("cycle", "task dependencies contain a cycle")
        now = done[0]
        finished++
        for (follower in dependents[done[1].toInt()]) {
            pending[follower] -= 1
            if (pending[follower] == 0) {
                ready.add(follower)
            }
        }
    }
    return now
}
