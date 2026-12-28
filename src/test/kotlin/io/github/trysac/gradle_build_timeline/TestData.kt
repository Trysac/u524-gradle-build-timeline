package io.github.trysac.gradle_build_timeline

internal fun task(
    path: String,
    startMs: Long,
    endMs: Long,
    vararg deps: String,
    outcome: Outcome = Outcome.EXECUTED,
): TaskRecord = TaskRecord(path, startMs, endMs, outcome, "T", deps.toList())

internal fun timelineOf(vararg tasks: TaskRecord): BuildTimeline = BuildTimeline(tasks.toList())

internal fun jsonLine(
    path: String,
    start: Long,
    end: Long,
    outcome: String = "EXECUTED",
    deps: List<String> = emptyList(),
): String {
    val list = deps.joinToString(",") { "\"$it\"" }
    return """{"path":"$path","startMs":$start,"endMs":$end,"outcome":"$outcome","type":"T","dependsOn":[$list]}"""
}
