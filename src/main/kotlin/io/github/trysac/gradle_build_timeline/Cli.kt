package io.github.trysac.gradle_build_timeline

import java.io.PrintStream
import java.nio.file.Path

private const val EXIT_OK = 0
private const val EXIT_OVER_LIMIT = 1
private const val EXIT_ERROR = 2
private const val MS_PER_SECOND = 1000L
private const val SECONDS_PER_MINUTE = 60L
private const val MINUTES_PER_HOUR = 60L
private const val USAGE =
    "usage: report <timeline.jsonl> -o <report.html> [--fail-over <n>ms|s|m|h]" +
        " | critical-path <timeline.jsonl> | init-script"
private val DURATION = Regex("(\\d{1,9})(ms|s|m|h)")

private class ReportOptions(
    val input: String,
    val output: String,
    val failOverMs: Long?,
)

private fun usage(): Nothing = throw TimelineException("usage", USAGE)

private fun parseDuration(text: String): Long {
    val match = DURATION.matchEntire(text) ?: throw TimelineException("usage", "invalid duration")
    val factor =
        when (match.groupValues[2]) {
            "ms" -> 1L
            "s" -> MS_PER_SECOND
            "m" -> MS_PER_SECOND * SECONDS_PER_MINUTE
            else -> MS_PER_SECOND * SECONDS_PER_MINUTE * MINUTES_PER_HOUR
        }
    return match.groupValues[1].toLong() * factor
}

private fun parseReport(args: List<String>): ReportOptions {
    var input: String? = null
    var output: String? = null
    var failOver: Long? = null
    var i = 0
    while (i < args.size) {
        when (val arg = args[i]) {
            "-o" -> {
                output = args.getOrNull(++i) ?: usage()
            }

            "--fail-over" -> {
                failOver = parseDuration(args.getOrNull(++i) ?: usage())
            }

            else -> {
                if (arg.startsWith("-") || input != null) {
                    usage()
                }
                input = arg
            }
        }
        i++
    }
    return ReportOptions(input ?: usage(), output ?: usage(), failOver)
}

private fun report(
    args: List<String>,
    out: PrintStream,
    err: PrintStream,
    baseDir: Path,
): Int {
    val options = parseReport(args)
    val timeline = TimelineReader.read(baseDir.resolve(options.input))
    HtmlReport.render(timeline, baseDir.resolve(options.output))
    timeline.warnings.forEach { err.println("warning: $it") }
    out.println(
        "wrote ${options.output}: ${timeline.tasks.size} tasks, build ${timeline.durationMs} ms, " +
            "critical path ${criticalPathMs(timeline)} ms",
    )
    val limit = options.failOverMs
    if (limit != null && timeline.durationMs > limit) {
        err.println("build took ${timeline.durationMs} ms, over the limit of $limit ms")
        return EXIT_OVER_LIMIT
    }
    return EXIT_OK
}

private fun printCriticalPath(
    args: List<String>,
    out: PrintStream,
    baseDir: Path,
): Int {
    val file = args.singleOrNull() ?: usage()
    criticalPath(TimelineReader.read(baseDir.resolve(file))).forEach { out.println(it) }
    return EXIT_OK
}

/**
 * Runs the command line: `report <timeline.jsonl> -o <report.html> [--fail-over <n>ms|s|m|h]`,
 * `critical-path <timeline.jsonl>` or `init-script`. Relative paths are resolved against [baseDir].
 *
 * Returns 0 on success, 1 when `--fail-over` is given and the build took longer, 2 on any error.
 */
public fun run(
    args: Array<String>,
    out: PrintStream,
    err: PrintStream,
    baseDir: Path = Path.of(""),
): Int {
    val rest = args.drop(1)
    return try {
        when (args.firstOrNull()) {
            "report" -> {
                report(rest, out, err, baseDir)
            }

            "critical-path" -> {
                printCriticalPath(rest, out, baseDir)
            }

            "init-script" -> {
                out.print(initScript())
                EXIT_OK
            }

            else -> {
                usage()
            }
        }
    } catch (e: TimelineException) {
        err.println("error [${e.code}]: ${e.message}")
        EXIT_ERROR
    }
}
