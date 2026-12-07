# Tasks

## 1. Contract

- [ ] 1.1 Pin `889f81b` with `scripts/contract-files.sh update`; verify: `contract-files.sh check` and `mvn clean verify`.

## 2. Connector

- [ ] 2.1 `loggerWritesEvent`, `http` and `firstHandling`; unit tests in `ErrorHandlingTest` and `HandledFailuresTest`: "Private flow and caller", "No HTTP source".
- [ ] 2.2 The warning at deployment. Tests: `src/it/logger-wrong-file` ("Wrong file"), `src/it/no-table/verify.groovy` ("No logger").
- [ ] 2.3 `tenavu/errors-with-logger.xml`, and the pinned build of the logger for `src/it`.

## 3. Tests with the logger (`mvn clean verify -Pintegration`)

- [ ] 3.1 `src/it/logger` (MUnit): "Import with the logger", "Last item of a flow's handler", "One event with the problem", "Called system's error", "Client error", "No HTTP response", "Database error", "Retries and composite".
- [ ] 3.2 `src/it/logger-missing`: "Without the logger".

## 4. Documentation

- [ ] 4.1 README, `docs/limits.md`, `AGENTS.md`; the README's XML checked by `src/it/logger/verify.groovy`.
