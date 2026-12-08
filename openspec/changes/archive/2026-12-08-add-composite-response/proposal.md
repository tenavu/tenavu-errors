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
  `referenceId` and Salesforce's `errorCode` as `upstreamCode`.
- A new error type, `TENAVU-ERRORS:INVALID_COMPOSITE`, for a value that is not a composite response.

## Contract change, first and in its own pull request (tenavu-contract)

- Section 3: a "composite responses" rule (draft in `design.md`).
- `schemas/problem.schema.json`, and `tenavu.problem.causes` in `schemas/log-event.schema.json`:
  optional `referenceId` and `upstreamCode` in a cause. Today both reject them.
- Vectors for the rule. Part of the draft 1.0. The pin here moves to its merge commit;
  `tenavu-logger` and `tenavu-tests` copy these schemas and take it when they next move theirs.

## Out of scope

- `/composite/graph`, `/composite/batch`, `/composite/sobjects` and `/composite/tree`.
- Anything else of a sub-request's body or headers: `message`, `fields`.
- An option to leave `referenceId` out: the operation logs nothing, so it reaches a log only if the
  application puts it there.
- Raising the error, and passing these causes into `tenavu-errors:handle`.
- A change to `tenavu-logger` here: for the outcome it already reads `vars.tenavuOutcome` `partial` and
  `vars.tenavuFailedStatuses`, which the application sets from the result, only when the outcome is `partial`.
  The new cause members in its events are a card of their own.
- Calling Salesforce, retrying sub-requests, a dependency on a Salesforce connector.

## Decisions (Bruno, 2026-12-08)

1. All failed, or an `allOrNone` rollback: `partial`.
2. Salesforce's `errorCode` is in the cause: some applications may not log `referenceId`, and the
   code is then what tells the causes apart.
3. Raising with these causes is out of scope.

## Implicit requirements

- **Errors and invalid input:** `INVALID_COMPOSITE` (requirement), never a silent `success`; with
  no row of the application it is answered as `ANY`, 500 `internal`. A non-repeatable stream given
  as `response` is consumed by the reading.
- **Limits:** at most 20 causes, the rest counted (requirement). The whole response is read into
  memory; no size limit of the connector's own: it is the application's own payload.
- **Repetition and idempotency:** `n/a`: reading has no effect.
- **Concurrency:** `n/a`: no shared state beyond the immutable table.
- **Security:** only a code-shaped `errorCode` of a sub-request's body in the result, and nothing of
  the response in the error (requirements).
- **Logs and observability:** no event and no log line; the logger gets `partial` from the
  application's variables.

## Documentation

- `README.md`: the operation and the variables for the logger; `docs/limits.md`: other composite
  resources, a non-repeatable stream is consumed, and no check against a real Salesforce org.
- Vault, after the merge: the tenavu project notes.
