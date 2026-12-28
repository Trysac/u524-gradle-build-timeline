# Architecture

`gradle-build-timeline` reads the task events recorded by a Gradle init script and analyses them.

| Part | Role |
|---|---|
| `build-timeline.init.gradle` (resource) | Build service listening to task completion; appends one JSON line per finished task. `initScript()` returns its text. |
| `InitScript.kt` | Loads the resource from the classpath. |
| `MiniJson.kt`, `TimelineReader.kt` | Strict JSON line reader with size and depth limits; a cut last line becomes a warning. |
| `Model.kt` | `TaskRecord`, `BuildTimeline`, `Outcome`, validated on construction. |
| `Graph.kt`, `Schedule.kt` | Topological order, and the schedule replay used for bottlenecks. |
| `Analysis.kt` | `criticalPath`, `parallelism`, `bottlenecks`, `compare`. |
| `HtmlReport.kt` | One HTML file with inline CSS, no script, and every name escaped. |
| `Cli.kt`, `Main.kt` | `run(args, out, err)` and the thin `main`. |
| `Results.kt`, `Text.kt`, `TimelineException.kt`, `BlankInputException.kt` | Result types, HTML escaping and clipping, the error type, and the input limit constants. |

## Decisions

- The critical path is the dependent chain with the largest total run time; ties go to the smaller path.
- Bottlenecks replay the schedule with the observed worker count (the largest number of tasks that ran together) and the observed dependencies. Each candidate task, the longest ones up to `maxCandidates`, is replayed with 0 ms; the saving is the difference of finish times, clamped at 0.
- The init script is a classpath resource; it is not a `.gradle` file in the source tree.
- Limits: file 64 MiB, line 1 Mi characters, 100,000 tasks, JSON depth 16, 4096 characters per path, 10,000 dependencies per task.
- Every error is a `TimelineException` with a stable `code`.
