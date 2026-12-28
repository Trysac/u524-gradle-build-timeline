package io.github.trysac.gradle_build_timeline

import java.util.EnumMap

/**
 * Outcome of a task in a Gradle build.
 *
 * @property label text label shown in reports
 * @property colour CSS colour of the outcome
 */
public enum class Outcome(
    public val label: String,
    public val colour: String,
) {
    /** The result was restored from the build cache. */
    FROM_CACHE("From cache", "#2e7d32"),

    /** The inputs did not change. */
    UP_TO_DATE("Up to date", "#78909c"),

    /** The task had no source files. */
    NO_SOURCE("No source", "#8d6e63"),

    /** The task was skipped. */
    SKIPPED("Skipped", "#f9a825"),

    /** The task failed. */
    FAILED("Failed", "#c62828"),

    /** The task ran its actions. */
    EXECUTED("Executed", "#1565c0"),
}

/**
 * One task of a build.
 *
 * @property path task path such as `:app:compileKotlin`
 * @property startMs start time in milliseconds
 * @property endMs end time in milliseconds, never before [startMs]
 * @property outcome how the task finished
 * @property type task type name, may be empty
 * @property dependsOn paths of the tasks this task depends on
 */
public data class TaskRecord(
    val path: String,
    val startMs: Long,
    val endMs: Long,
    val outcome: Outcome,
    val type: String = "",
    val dependsOn: List<String> = emptyList(),
) {
    init {
        val problem =
            when {
                path.isEmpty() || path.length > MAX_PATH_CHARS -> "task path is empty or too long"
                endMs < startMs -> "task ends before it starts: ${clip(path)}"
                dependsOn.size > MAX_DEPENDENCIES -> "too many dependencies: ${clip(path)}"
                else -> null
            }
        if (problem != null) {
            throw TimelineException("invalid_task", problem)
        }
    }

    /** Run time of the task in milliseconds. */
    val durationMs: Long get() = endMs - startMs
}

/**
 * The tasks of one build.
 *
 * @param tasks the task records, with unique paths
 * @param warnings problems found while reading, such as an ignored cut line
 */
public class BuildTimeline(
    tasks: List<TaskRecord>,
    warnings: List<String> = emptyList(),
) {
    /** Limits of a timeline. */
    public companion object {
        /** Maximum number of tasks of one timeline. */
        public const val MAX_TASKS: Int = 100_000
    }

    /** The task records. */
    public val tasks: List<TaskRecord> = tasks.toList()

    /** Problems found while reading. */
    public val warnings: List<String> = warnings.toList()

    /** The task records by path. */
    public val byPath: Map<String, TaskRecord>

    /** Earliest start time, 0 when empty. */
    public val startMs: Long

    /** Latest end time, 0 when empty. */
    public val endMs: Long

    init {
        if (this.tasks.size > MAX_TASKS) {
            throw TimelineException("too_many_tasks", "a timeline holds at most $MAX_TASKS tasks")
        }
        byPath = this.tasks.associateBy { it.path }
        if (byPath.size != this.tasks.size) {
            throw TimelineException("duplicate_task", "a task path appears twice")
        }
        startMs = this.tasks.minOfOrNull { it.startMs } ?: 0L
        endMs = this.tasks.maxOfOrNull { it.endMs } ?: 0L
    }

    /** Length of the build in milliseconds. */
    public val durationMs: Long get() = endMs - startMs

    /** Number of tasks per outcome; every outcome is present, also with 0. */
    public fun outcomeCounts(): Map<Outcome, Int> {
        val counts = EnumMap<Outcome, Int>(Outcome::class.java)
        Outcome.entries.forEach { counts[it] = 0 }
        tasks.forEach { counts[it.outcome] = counts.getValue(it.outcome) + 1 }
        return counts
    }
}
