# Estimate bottlenecks by replaying the schedule

Status: accepted (generated, pending human review)

## Context

Zeroing one task in a recorded build cannot be measured directly. The recorded start times contain waiting caused by worker limits and dependencies, so subtracting the task time from the build length is wrong when other tasks run in parallel.

## Decision

Bottlenecks are computed by a deterministic list-scheduling replay: tasks start in observed start order as soon as their dependencies are done and one of the observed number of workers (largest concurrency) is free. The baseline and each candidate with a duration of 0 ms are replayed, and the saving is the difference. Only the longest candidates are tried (default 50). The JSON lines are read by a small strict parser to keep the library free of dependencies.

## Consequences

Savings are estimates of the replayed schedule, clamped to zero because greedy scheduling can have anomalies. Cost is O(candidates * n log n). Cycles in the dependencies are reported as a typed error. No third-party JSON library is needed, at the price of maintaining a small parser with explicit limits.
