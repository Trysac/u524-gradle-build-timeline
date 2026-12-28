package io.github.trysac.gradle_build_timeline

/** Dependencies of [task] that are tasks of [timeline], without duplicates. */
internal fun presentDeps(
    timeline: BuildTimeline,
    task: TaskRecord,
): List<String> = task.dependsOn.distinct().filter { it in timeline.byPath }

/** Tasks of [timeline] with every task after its dependencies; throws `cycle` on a cycle. */
internal fun topologicalOrder(timeline: BuildTimeline): List<TaskRecord> {
    val pending = HashMap<String, Int>()
    val dependents = HashMap<String, MutableList<TaskRecord>>()
    val queue = ArrayDeque<TaskRecord>()
    for (task in timeline.tasks) {
        val deps = presentDeps(timeline, task)
        pending[task.path] = deps.size
        deps.forEach { dependents.getOrPut(it) { mutableListOf() }.add(task) }
        if (deps.isEmpty()) {
            queue.add(task)
        }
    }
    val order = ArrayList<TaskRecord>(timeline.tasks.size)
    while (queue.isNotEmpty()) {
        val task = queue.removeFirst()
        order.add(task)
        for (next in dependents[task.path].orEmpty()) {
            val left = pending.getValue(next.path) - 1
            pending[next.path] = left
            if (left == 0) {
                queue.add(next)
            }
        }
    }
    if (order.size != timeline.tasks.size) {
        throw TimelineException("cycle", "task dependencies contain a cycle")
    }
    return order
}
