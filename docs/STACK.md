# Stack

## Used

| Tool | Why |
|---|---|
| Kotlin 2 (JVM 21) | The library language; the standard library is the only runtime dependency. |
| Gradle (Kotlin DSL) | Build of the library; the init script targets the Gradle 9 build service API. |
| JUnit 5 | Example-based tests, including a `conformance` tag for the test that runs a real Gradle build. |
| jqwik | Property-based tests of the analysis and the text helpers. |
| Java `ProcessBuilder` | Runs the command line as a separate process in one test. |

## Discarded

| Tool | Why not |
|---|---|
| Maven | Gradle is the build the Kotlin tooling is made for. |
| Dokka | KDoc on the public API is kept in the sources; a rendered site is not needed for a small library. |
| Shell scripts for gates | Not portable to Windows; the gates are a Java program in `scripts/Check.java`. |
