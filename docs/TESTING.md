# Testing

## Running

```sh
java scripts/Gradle.java test   # JUnit 5 and jqwik tests
java scripts/Check.java         # every gate, as CI runs it
```

## Test files

- `AnalysisTest.kt`: critical path (chain, empty input, cycle, unknown dependencies, tie break), parallelism (single task intervals, joined intervals, idle gaps, empty input), bottlenecks (ordering, `maxCandidates` limit and validation), and `compare` (slower tasks, new tasks, negative threshold).
- `AnalysisPropertiesTest.kt`: jqwik properties `criticalPathBounds` (critical path between the longest task and the build length), a brute-force comparison of `criticalPathMs`, and ordering of bottleneck savings.
- `CliTest.kt`: `report`, `critical-path` and `init-script` commands in process, exit codes 0, 1 and 2, the cut-line warning, and a separate process started with `ProcessBuilder`.
- `GradleConformanceTest.kt`: tagged `conformance`; runs `scripts/Gradle.java` with the init script on a small project in a temporary folder and reads the result. It needs a download, so it runs in CI with `FABRICA_CI=1`.
- `HtmlReportTest.kt`: escaping of task names, title and warnings; no script and no other hosts; outcome colours and labels; critical path marking; row limit; writing one file; empty timeline.
- `InitScriptTest.kt`: the script text contains the required fields and outcomes, and the resource is on the classpath.
- `LiteralsTest.kt`: the critical path example, reading of `UP_TO_DATE` and `NO_SOURCE`, and the `thresholdMs` filter.
- `ModelTest.kt`: task duration, invalid tasks, duplicate paths, the task count limit, timeline bounds and outcome counts, and error message length.
- `TextTest.kt` and `TextPropertiesTest.kt`: HTML escaping and clipping, with a property that escaped text has no markup characters.
- `TimelineReaderTest.kt`: parsing of lines, a cut last line as a warning, blank input, Windows line endings, and string escapes.
- `TestData.kt`: shared helpers (`task`, `timelineOf`, `jsonLine`); not a test class.

## Policy

- Tests exercise the public API and assert returned values, thrown exceptions (`assertThrows`) and their codes.
- Property tests state invariants of the analysis.
- Tests use no network and no wall clock, except the `conformance` test, which runs Gradle.

## Layout

Tests live in `src/test/kotlin/io/github/trysac/gradle_build_timeline/`, one `*Test.kt` class per area.
