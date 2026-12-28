# gradle-build-timeline

Records the start and end time of every task of a Gradle build with an init script and draws a timeline with the critical path and the slow tasks. Nothing is uploaded: the data is one local JSON lines file and the report is one local HTML file. A slow build hides which tasks really block the others; this library answers that from local files only.

## Installation

The package is not published. Install from the repository:

```
git clone https://github.com/Trysac/u524-gradle-build-timeline
cd u524-gradle-build-timeline
java scripts/Gradle.java jar
```

The library is `io.github.trysac:gradle-build-timeline`, package `io.github.trysac.gradle_build_timeline`. It needs JVM 21 and the Kotlin standard library only.

## Usage

1. Save the init script: `java -cp <jar>:<kotlin-stdlib.jar> io.github.trysac.gradle_build_timeline.MainKt init-script > build-timeline.init.gradle`, or call `initScript()` in code.
2. Run your build with `--init-script build-timeline.init.gradle`. One JSON line per task is written to `timeline.jsonl` in the start directory (change it with `-PbuildTimeline.output=<file>`), with the fields `path`, `startMs`, `endMs`, `outcome`, `type` and `dependsOn`. The file is truncated when the build starts.
3. Read, analyse and draw it:

```kotlin
import io.github.trysac.gradle_build_timeline.*
import java.nio.file.Path

fun main() {
    val timeline = TimelineReader.read(Path.of("timeline.jsonl"))
    println(criticalPath(timeline))
    println(bottlenecks(timeline).take(3))
    HtmlReport.render(timeline, Path.of("report.html"))
}
```

Command line (main class `io.github.trysac.gradle_build_timeline.MainKt`; the jar does not bundle the Kotlin standard library, so put `kotlin-stdlib` on the classpath too, e.g. `java -cp <jar>:<kotlin-stdlib.jar> io.github.trysac.gradle_build_timeline.MainKt init-script`):

- `report <timeline.jsonl> -o <report.html> [--fail-over <n>ms|s|m|h]`
- `critical-path <timeline.jsonl>`
- `init-script`

Exit codes: 0 on success, 1 when `--fail-over` is given and the build took longer than the limit, 2 on any error. Durations such as `10m`, `660s`, `500ms` or `1h` are accepted, with at most 9 digits.

The init script uses the Gradle 9 build service and task completion listener API and reads task dependencies when the task graph is ready. Run the build with the configuration cache off. The script was not run against a particular Gradle version in the local checks; the `conformance` test runs it in a real build in CI.

## Public API

- `TimelineReader.read(path: Path): BuildTimeline` and `TimelineReader.parse(text: String): BuildTimeline`. A cut last line is ignored and listed in `warnings`.
- `BuildTimeline(tasks, warnings)` with `tasks`, `byPath`, `startMs`, `endMs`, `durationMs` and `outcomeCounts()`.
- `TaskRecord(path, startMs, endMs, outcome, type, dependsOn)` with `durationMs`.
- `Outcome`: `FROM_CACHE`, `UP_TO_DATE`, `NO_SOURCE`, `SKIPPED`, `FAILED`, `EXECUTED`, each with a `label` and a `colour`.
- `criticalPath(timeline): List<String>` and `criticalPathMs(timeline): Long`. Ties are broken by the smaller task path; dependencies on unknown tasks are ignored.
- `parallelism(timeline): ParallelismResult` with `average`, `maxConcurrent` and `singleTaskIntervals`.
- `bottlenecks(timeline, maxCandidates = 50): List<Bottleneck>`, each with `path` and `savedMs`. The savings come from replaying the schedule and are estimates, never negative.
- `compare(before, after, thresholdMs = 0): Comparison` with `slower` and `added`.
- `HtmlReport.render(timeline, output: Path? = null, title: String): String`. When `output` is given the HTML is also written to that file.
- `initScript(): String` and `run(args, out, err, baseDir): Int`.

Errors are `TimelineException` with a stable `code`: `invalid_json`, `invalid_line`, `line_too_long`, `invalid_task`, `duplicate_task`, `too_many_tasks`, `cycle`, `invalid_argument`, `file_too_large`, `io_error` and `usage`. Messages are cut to 200 characters.

Limits: a timeline file up to 64 MiB; a line up to 1,048,576 characters; up to 100,000 tasks; a task path up to 4096 characters; up to 10,000 dependencies per task; JSON nesting up to 16 levels. The HTML report shows the first 2000 tasks and the 10 largest bottlenecks.

See [docs/SECURITY.md](docs/SECURITY.md) for the threat model.

## How to verify

```
java scripts/Check.java
java scripts/Gradle.java test
FABRICA_CI=1 java scripts/Gradle.java test
```

The first runs every gate, the second the unit and property tests, the third also the `conformance` test that runs the init script in a real build.

## Out of scope

The library does not profile code inside a task, does not upload data to any service, and does not read builds of other tools.

## License

MIT.
