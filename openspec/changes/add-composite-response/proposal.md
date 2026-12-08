# Read the failed parts of a Salesforce composite response

## Why

Salesforce's `/composite` answers 200 while sub-requests fail, so no Mule error is raised and the
default handling never sees them (SW-325; ADR-008). The contract (section 3, end of the migration
table) already gives this to the error connector, as the outcome `partial`.

## What changes

- A new operation, `tenavu-errors:read-composite`. Parameter `response` (default `#[payload]`).
  Result: `outcome` (`success`, `partial` or `failure`), `causes`, `causesOmitted` and
  `failedStatuses`. It raises nothing for failed sub-requests and writes no event: the application
  decides what to do.
- One cause for each failed sub-request, decided by the error table from its status, with its
  `referenceId`.
- A new error type, `TENAVU-ERRORS:INVALID_COMPOSITE`, for a value that is not a composite response.

## Contract change, first and in its own pull request (tenavu-contract)

- Section 3: a "composite responses" rule: which sub-requests failed, the outcome, and how a cause
  is decided.
- `schemas/problem.schema.json`, and `tenavu.problem.causes` in `schemas/log-event.schema.json`:
  an optional `referenceId` in a cause. Today both reject it.
- Vectors for the rule. A minor version (section 5). The pin here moves to its merge commit.

## Out of scope

- `/composite/graph`, `/composite/batch`, `/composite/sobjects` and `/composite/tree`.
- Anything of a sub-request's body: `errorCode`, `message`, `fields`.
- Raising the error, and passing these causes into `tenavu-errors:handle`.
- Any change to `tenavu-logger`: it already reads `vars.tenavuOutcome` `partial` and
  `vars.tenavuFailedStatuses`, which the application sets from the result.
- Calling Salesforce, retrying sub-requests, a dependency on a Salesforce connector.

## Open questions (the spec follows the recommendation)

1. **Nothing succeeded** (all failed, or an `allOrNone` rollback): the outcome is `failure`
   (recommended, nothing was done). The alternative is always `partial` when something failed.
2. **Salesforce's `errorCode`**: left out (recommended, the contract's floor takes nothing of a
   called system's body). The cost: after an `allOrNone` rollback the cause that broke and those
   halted look alike, and the application tells them apart by `referenceId` in its own payload.
3. **Raising with these causes**, so the caller's problem lists them: out of scope (recommended,
   the card asks only for the operation).

## Implicit requirements

- **Errors and invalid input:** `INVALID_COMPOSITE` (requirement); never a silent `success`.
- **Limits:** at most 20 causes, the rest counted (requirement). The whole response is read into
  memory; no size limit of the connector's own.
- **Repetition and idempotency:** `n/a`: reading has no effect.
- **Concurrency:** `n/a`: no shared state beyond the immutable table.
- **Security:** nothing of a sub-request's body or headers in the result or in the error
  (requirements).
- **Logs and observability:** no event and no log line; the logger gets `partial` from the
  application's variables.

## Documentation

- `README.md`: the operation and the variables for the logger; `docs/limits.md`: other composite
  resources, and no check against a real Salesforce org.
- Vault, after the merge: the tenavu project notes.
