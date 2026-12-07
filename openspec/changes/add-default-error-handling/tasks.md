## 0. Contract

- [x] 0.1 A pull request in `tenavu-contract` for the two rules of the proposal's question 7, and move the pin to its commit. Verify: `scripts/check.py` there.

## 1. Probe the runtime (throwaway, Mule CE)

- [x] 1.1 Show that the operation can (a) tell a `raise-error` from an error-mapped component, (b) tell an HTTP source from another inside a referenced flow, (c) hand the listener the problem with its media type, (d) see the same `error.cause` through an APIkit router and in the `suppressedErrors` of `until-successful`. Verify: a throwaway MUnit run, result in `design.md`; stop and revise the spec if one fails.

## 2. Build

- [x] 2.1 `pom.xml` (extension, `-parameters`, `.mvn/settings.xml` without servers), `mise.toml`, contract files pinned at `c260d13` with the check script of `tenavu-logger`. Verify: `mvn clean verify`; `scripts/contract-files.sh check <checkout>`.
- [ ] 2.2 `.github/workflows/ci.yml` from the reusable workflows of `tenavu/.github` (the approver pushes it: the agent's token has no `workflow` scope). Verify: CI green on the pull request.

## 3. Response (`error-response`)

- [x] 3.1 Table, lookup, retries, pass-up, Retry-After, composite. Verify, unit: `ErrorVectorsTest` ("Vectors", "Same status", "Different statuses", "Too many", "Trusted problem", "Untrusted problem", "Invalid lower member", "Composite" (`error-response`), "Retry-After", "Other status", "Passed-up errors win", "Handling breaks") and `DecisionTest` ("Malformed Retry-After"); every response validated against the problem schema.
- [x] 3.2 Floor on the `raise-error` message. Verify, unit: `FloorVectorsTest` ("Secret in the message", and the floor cases of the requirement).
- [x] 3.3 Real errors. Verify, MUnit `response-test-suite.xml`: "Called system", "Retried error", "APIkit", "raise-error message", "Mapped type", "Unreadable body", and one run each of "Same status", "Too many" (`parallel-foreach`) and "Retry-After".

## 4. Handler and configuration (`error-handling`)

- [x] 4.1 Operation, global configuration, `tenavu/errors.xml`. Verify, MUnit `handler-test-suite.xml`: "Default handler", "Last item of a flow's handler", "Listener response", "No runtime log block", "Errors given", "Errors of another shape", "Mixed items", "Unset variables".
- [x] 4.2 Deployment checks and catalogs. Verify, invoker applications under `src/it` with lazy initialisation off, each `verify.groovy` asserting the build result and the named file or property (integration): "No table", "Next to the application's own configuration", "Invalid table", "Missing environment name", "Company catalog from a jar".

## 5. Event (`error-event`)

- [x] 5.1 Minimal event. Verify, unit `ErrorEventTest` against the schema and the attribute vectors ("Error type that looks like a secret") and MUnit `event-test-suite.xml`: "Server error", "Nothing else", "Client error", "No HTTP response", "Database error".
- [x] 5.2 One event. Verify, MUnit `event-test-suite.xml`: "Private flow and caller", "Retries", "Composite", "APIkit", "Concurrent failures"; unit `HandledFailuresTest`: "Memory full".

## 6. Documentation

- [x] 6.1 `README.md`, `docs/limits.md`, `AGENTS.md` build and CI lines. Verify: the README's XML is the one an invoker application runs.
