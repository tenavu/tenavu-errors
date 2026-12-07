# Tasks

## 1. Contract

- [x] 1.1 Pin `889f81b` with `scripts/contract-files.sh update`, and in the README; "Vectors", "Called system", "Retried error", "APIkit" stay proven by `ErrorVectorsTest` and the MUnit suites; verify: `contract-files.sh check` and `mvn clean verify`.

## 2. Connector (`mvn clean verify`)

- [x] 2.1 `loggerWritesEvent`, `answersHttp` and `firstHandling`; JUnit in a new `ErrorHandlingTest`: "Result in a private flow and its caller", "No HTTP source", "First handling unknown", "Handling breaks with the logger", and no event with the flag set. The minimal event's "Server error", "Client error", "No HTTP response" and "Database error" stay proven by `src/test/munit/event-test-suite.xml` and `ErrorEventTest`.
- [x] 2.2 The two warnings. MUnit, `src/test/munit/handler-test-suite.xml`, with a second configuration with the flag set: "No logger", "Flag without the logger".
- [x] 2.3 `tenavu/errors-with-logger.xml`; new JUnit `ShippedHandlersTest`: same global names and variables as `tenavu/errors.xml`, no `<configuration>`, the flag set, the logger call inside the `choice` and `try`.

## 3. With the logger (`tenavu/tenavu-tests`, its own pull request, run before this one is merged)

- [x] 3.1 One application importing the new file, MUnit: "Import with the logger", "Last item of a flow's handler", "One event with the problem", "Called system's error", "Client error with the logger", "No HTTP response with the logger", "Database error with the logger", "Retries and composite", "Logger fails".
- [x] 3.2 Small applications: "Wrong file", "Without the logger".

## 4. Documentation

- [x] 4.1 README, `docs/limits.md`, `AGENTS.md` (where the tests with the logger are).
- [x] 4.2 At the archive, widen the Purpose of `error-event` to both events.
- [x] 4.3 Record in the pull request the run of `tenavu-tests` and its commits.
