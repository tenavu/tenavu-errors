# Add the handler that hands the problem to tenavu-logger

## Why

The plugin ships only `tenavu/errors.xml`, so an application with `tenavu-logger` still gets the
connector's minimal event: no real message, no causes, no called system's body (SW-369; ADR-008).
`tenavu-logger` already takes the problem (tenavu/tenavu-logger#39).

## What changes

- A second shipped file, `tenavu/errors-with-logger.xml`, with the same global names as
  `tenavu/errors.xml` (`tenavu-errors`, `tenavu-errors-on-error`, `tenavu-errors-config`): the
  application changes only the `import`. It calls `tenavu-logger:log` with the problem, once for
  each failure, and the connector writes no event of its own.
- New public names: the configuration attribute `loggerWritesEvent` (default `false`), and the
  result members `answersHttp` and `firstHandling` of `tenavu-errors:handle`.
- A warning at deployment when `tenavu/errors.xml` is used in an application that has
  `tenavu-logger`.
- The contract pin moves to `889f81b` (tenavu/tenavu-contract#26).

## Out of scope

- Any change to `tenavu-logger` or to the contract.
- A Maven dependency on the logger: the application declares it.
- The business key, `tenavu/policy.yaml`, audit, the Salesforce composite.

## Implicit requirements

- **Errors and invalid input:** handling never fails, as today. Importing the new file without the
  logger stops the build and the deployment by the runtime's own XML validation; both files imported stop it by
  duplicate global names. A failing call to the logger does not change the answer (requirement).
- **Limits:** `n/a`: the logger owns the size limit of its event; the memory of handled failures
  is unchanged.
- **Repetition and idempotency:** one call to the logger for each failure, by the same rule as the
  minimal event (requirement).
- **Concurrency:** the same shared memory; `n/a` beyond the existing scenario.
- **Security:** the handler passes the logger the problem the caller gets, and the logger reads the current
  error itself (its default); masking and the omission of database messages are the logger's
  (scenario for the database).
- **Logs and observability:** the subject of the change.

## Documentation

- `README.md`: installing with the logger, the new names, the event; `docs/limits.md`.
- `AGENTS.md`: how the tests get `tenavu-logger`.
- Vault, after the merge: the tenavu project notes.
