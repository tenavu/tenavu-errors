# Tasks

## 1. Contract

- [ ] 1.1 Pin `889f81b` with `scripts/contract-files.sh update`, and in the README; "Vectors", "Called system", "Retried error", "APIkit" stay proven by `ErrorVectorsTest` and the MUnit suites; verify: `contract-files.sh check` and `mvn clean verify`.

## 2. Connector

- [ ] 2.1 `loggerWritesEvent`, `answersHttp` and `firstHandling`; unit tests in a new `ErrorHandlingTest`: "Result in a private flow and its caller", "No HTTP source", "First handling unknown", "Handling breaks with the logger", and no event with the flag set. The minimal event's "Server error", "Client error", "No HTTP response" and "Database error" stay proven by `src/test/munit/event-test-suite.xml` and `ErrorEventTest`.
- [ ] 2.2 The warning at deployment. Tests: `src/it/logger-wrong-file` ("Wrong file"), `src/it/no-table/verify.groovy` ("No logger"), `src/it/logger-flag-without-logger` ("Flag without the logger").
- [ ] 2.3 `tenavu/errors-with-logger.xml`, and the setup project that builds the pinned logger; verify: `mvn clean verify -Pintegration`.

## 3. Tests with the logger (`mvn clean verify -Pintegration`)

- [ ] 3.1 `src/it/logger` (MUnit): "Import with the logger", "Last item of a flow's handler", "One event with the problem", "Called system's error", "Client error with the logger", "No HTTP response with the logger", "Database error with the logger", "Retries and composite", "Logger fails".
- [ ] 3.2 `src/it/logger-missing`: "Without the logger".

## 4. Documentation

- [ ] 4.1 README, `docs/limits.md`, `AGENTS.md`; the README's XML checked by `src/it/logger/verify.groovy`.
- [ ] 4.2 At the archive, widen the Purpose of `error-event` to both events.
- [ ] 4.3 Record in the pull request the local and the manual integration run.
