package io.github.trysac.gradle_build_timeline

import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.util.Locale

private const val CSS =
    "body{font-family:sans-serif;margin:1rem}" +
        ".row{display:flex;align-items:center;font-size:12px;margin:1px 0}" +
        ".name{width:28%;overflow:hidden;text-overflow:ellipsis;white-space:nowrap}" +
        ".track{position:relative;flex:1;height:14px;background:#eeeeee}" +
        ".bar{position:absolute;top:0;height:14px;min-width:2px}" +
        ".crit{outline:2px solid #000000}" +
        ".meta{width:26%;padding-left:8px}" +
        ".sw{display:inline-block;width:12px;height:12px;margin-right:6px}" +
        "td,th{padding:2px 10px;text-align:left}"

private fun pct(value: Double): String = String.format(Locale.ROOT, "%.3f", value)

/** Draws a build timeline as one self-contained HTML file without scripts. */
public object HtmlReport {
    private const val MAX_ROWS = 2000
    private const val BOTTLENECK_ROWS = 10
    private const val PERCENT = 100.0
    private const val MIN_WIDTH = 0.2

    /**
     * Renders [timeline] and returns the HTML; when [output] is given the HTML is also written
     * to that file. Every task name is escaped; the page has no script and loads nothing from
     * other hosts.
     *
     * @throws TimelineException with code `io_error` when the file cannot be written
     */
    public fun render(
        timeline: BuildTimeline,
        output: Path? = null,
        title: String = "Gradle build timeline",
    ): String {
        val html = document(timeline, title)
        if (output != null) {
            try {
                Files.writeString(output, html)
            } catch (e: IOException) {
                throw TimelineException("io_error", "cannot write the report", e)
            }
        }
        return html
    }

    private fun document(
        timeline: BuildTimeline,
        title: String,
    ): String =
        buildString {
            append("<!DOCTYPE html>\n<html lang=\"en\"><head><meta charset=\"utf-8\">\n")
            append("<meta http-equiv=\"Content-Security-Policy\" ")
            append("content=\"default-src 'none'; style-src 'unsafe-inline'\">\n")
            append("<title>${escapeHtml(title)}</title>\n<style>$CSS</style></head><body>\n")
            append("<h1>${escapeHtml(title)}</h1>\n")
            summary(timeline)
            outcomes(timeline)
            rows(timeline)
            bottleneckTable(timeline)
            append("</body></html>\n")
        }

    private fun StringBuilder.summary(t: BuildTimeline) {
        val par = parallelism(t)
        append("<p>Build time: ${t.durationMs} ms. Tasks: ${t.tasks.size}. ")
        append("Critical path: ${criticalPathMs(t)} ms. ")
        append("Average parallelism: ${String.format(Locale.ROOT, "%.2f", par.average)}. ")
        append("Intervals with a single task: ${par.singleTaskIntervals.size}.</p>\n")
        if (t.warnings.isNotEmpty()) {
            append("<ul>")
            t.warnings.forEach { append("<li>${escapeHtml(it)}</li>") }
            append("</ul>\n")
        }
    }

    private fun StringBuilder.outcomes(t: BuildTimeline) {
        append("<h2>Outcomes</h2>\n<table><tr><th>Outcome</th><th>Tasks</th></tr>\n")
        for ((outcome, count) in t.outcomeCounts()) {
            append("<tr><td><span class=\"sw\" style=\"background:${outcome.colour}\"></span>")
            append("${outcome.label}</td><td>$count</td></tr>\n")
        }
        append("</table>\n")
    }

    private fun StringBuilder.rows(t: BuildTimeline) {
        val critical = criticalPath(t).toSet()
        val span = maxOf(1L, t.durationMs).toDouble()
        append("<h2>Timeline</h2>\n")
        val ordered = t.tasks.sortedWith(compareBy<TaskRecord>({ it.startMs }, { it.path }))
        for (task in ordered.take(MAX_ROWS)) {
            val left = (task.startMs - t.startMs) / span * PERCENT
            val width = maxOf(MIN_WIDTH, task.durationMs / span * PERCENT)
            val onPath = task.path in critical
            append("<div class=\"row\"><span class=\"name\">${escapeHtml(task.path)}</span>")
            append("<span class=\"track\"><span class=\"bar${if (onPath) " crit" else ""}\" ")
            append("style=\"left:${pct(left)}%;width:${pct(width)}%;")
            append("background:${task.outcome.colour}\"></span></span>")
            append("<span class=\"meta\">${task.outcome.label}, ${task.durationMs} ms")
            append(if (onPath) ", critical path" else "")
            append("</span></div>\n")
        }
        if (ordered.size > MAX_ROWS) {
            append("<p>Showing the first $MAX_ROWS tasks.</p>\n")
        }
    }

    private fun StringBuilder.bottleneckTable(t: BuildTimeline) {
        append("<h2>Bottlenecks</h2>\n<table><tr><th>Task</th><th>Saved if 0 ms</th></tr>\n")
        for (item in bottlenecks(t).take(BOTTLENECK_ROWS)) {
            append("<tr><td>${escapeHtml(item.path)}</td><td>${item.savedMs} ms</td></tr>\n")
        }
        append("</table>\n")
    }
}
