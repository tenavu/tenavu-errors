# Read the failed parts of a Salesforce composite response

## Why

Salesforce's `/composite` answers 200 while sub-requests fail, so no Mule error is raised and the
default handling never sees them (SW-325; ADR-008). The contract (section 4, after the migration
table) already gives this to the error connector, as the outcome `partial`.

## What changes

- A new operation, `tenavu-errors:read-composite`. It takes the configuration and `response`
  (default `#[payload]`), and is used with `target`. Result: `outcome` (`success` or `partial`), `causes`, `causesOmitted` and
  `failedStatuses`. It raises nothing for failed sub-requests and writes no event: the application
  decides what to do.
- One cause for each failed sub-request, decided by the error table from its status, with its
  `referenceId`.
- A new error type, `TENAVU-ERRORS:INVALID_COMPOSITE`, for a value that is not a composite response.

## Contract change, first and in its own pull request (tenavu-contract)

- Section 3: a "composite responses" rule (draft in `design.md`).
- `schemas/problem.schema.json`, and `tenavu.problem.causes` in `schemas/log-event.schema.json`:
  an optional `referenceId` in a cause. Today both reject it.
- Vectors for the rule. Part of the draft 1.0. The pin here moves to its merge commit;
  `tenavu-logger` and `tenavu-tests` copy these schemas and take it when they next move theirs.

## Out of scope

- `/composite/graph`, `/composite/batch`, `/composite/sobjects` and `/composite/tree`.
- Anything of a sub-request's body: `errorCode`, `message`, `fields`.
- Raising the error, and passing these causes into `tenavu-errors:handle`.
- Any change to `tenavu-logger`: it already reads `vars.tenavuOutcome` `partial` and
  `vars.tenavuFailedStatuses`, which the application sets from the result, only when the outcome is `partial`.
- Calling Salesforce, retrying sub-requests, a dependency on a Salesforce connector.

## Open questions (the spec follows the recommendation)

1. **Nothing succeeded** (all failed, or an `allOrNone` rollback): the outcome is `partial`
   (recommended: it is what SW-325 agreed, and the only value `tenavu-logger` reads from
   `vars.tenavuOutcome`). Telling it apart as `failure` would also change the logger and the contract.
2. **Salesforce's `errorCode`**: left out (recommended, the contract's floor takes nothing of a
   called system's body). The cost: after an `allOrNone` rollback the cause that broke and those
   halted look alike, and the application tells them apart by `referenceId` in its own payload.
3. **Raising with these causes**, so the caller's problem lists them: out of scope (recommended,
   the card asks only for the operation).

## Implicit requirements

- **Errors and invalid input:** `INVALID_COMPOSITE` (requirement), never a silent `success`; with
  no row of the application it is answered as `ANY`, 500 `internal`. A non-repeatable stream given
  as `response` is consumed by the reading.
- **Limits:** at most 20 causes, the rest counted (requirement). The whole response is read into
  memory; no size limit of the connector's own: it is the application's own payload.
- **Repetition and idempotency:** `n/a`: reading has no effect.
- **Concurrency:** `n/a`: no shared state beyond the immutable table.
- **Security:** nothing of a sub-request's body or headers in the result or in the error
  (requirements).
- **Logs and observability:** no event and no log line; the logger gets `partial` from the
  application's variables.

## Documentation

- `README.md`: the operation and the variables for the logger; `docs/limits.md`: other composite
  resources, a non-repeatable stream is consumed, and no check against a real Salesforce org.
- Vault, after the merge: the tenavu project notes.
