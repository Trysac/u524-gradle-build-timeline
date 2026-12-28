package io.github.trysac.gradle_build_timeline

import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path

private fun invalid(message: String): Nothing = throw TimelineException("invalid_line", message)

private fun text(
    obj: Map<*, *>,
    key: String,
): String = obj[key] as? String ?: invalid("$key must be a string")

private fun number(
    obj: Map<*, *>,
    key: String,
): Long = obj[key] as? Long ?: invalid("$key must be a number")

private fun dependencies(obj: Map<*, *>): List<String> =
    when (val value = obj["dependsOn"]) {
        null -> emptyList()
        is List<*> -> value.map { it as? String ?: invalid("dependsOn must hold strings") }
        else -> invalid("dependsOn must be an array")
    }

private fun parseLine(line: String): TaskRecord {
    if (line.length > TimelineReader.MAX_LINE_CHARS) {
        throw TimelineException("line_too_long", "line exceeds the limit")
    }
    val obj = MiniJson(line).parseDocument() as? Map<*, *> ?: invalid("line is not an object")
    val name = text(obj, "outcome")
    val outcome = Outcome.entries.firstOrNull { it.name == name } ?: invalid("unknown outcome")
    val type = obj["type"]?.let { it as? String ?: invalid("type must be a string") }.orEmpty()
    return TaskRecord(
        text(obj, "path"),
        number(obj, "startMs"),
        number(obj, "endMs"),
        outcome,
        type,
        dependencies(obj),
    )
}

/** Reads the JSON lines written by the init script (see [initScript]). */
public object TimelineReader {
    /** Largest accepted file, in bytes. */
    public const val MAX_FILE_BYTES: Long = 64L * 1024 * 1024

    /** Largest accepted line, in characters. */
    public const val MAX_LINE_CHARS: Int = 1 shl 20

    /**
     * Reads the timeline file at [path].
     *
     * @throws TimelineException when the file cannot be read, is too large or has a bad line
     */
    public fun read(path: Path): BuildTimeline {
        val content =
            try {
                if (Files.size(path) > MAX_FILE_BYTES) {
                    throw TimelineException("file_too_large", "timeline file is too large")
                }
                Files.readString(path)
            } catch (e: IOException) {
                throw TimelineException("io_error", "cannot read the timeline file", e)
            }
        return parse(content)
    }

    /**
     * Parses timeline [text], one JSON object per line. A bad last line (for example a line cut
     * by a killed build) is ignored and reported in the warnings of the result.
     *
     * @throws TimelineException when any other line is bad
     */
    public fun parse(text: String): BuildTimeline {
        val lines = text.lines().withIndex().filter { it.value.isNotBlank() }
        val lastIndex = lines.lastOrNull()?.index
        val tasks = ArrayList<TaskRecord>()
        val warnings = ArrayList<String>()
        for ((index, line) in lines) {
            try {
                tasks.add(parseLine(line))
            } catch (e: TimelineException) {
                if (index != lastIndex) {
                    throw TimelineException(e.code, "line ${index + 1}: ${e.message}", e)
                }
                warnings.add("line ${index + 1} is incomplete and was ignored")
            }
        }
        return BuildTimeline(tasks, warnings)
    }
}
