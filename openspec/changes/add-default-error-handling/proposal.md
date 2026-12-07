## Why

A Mule application answers a failure with whatever its handlers happen to build, and by default
the HTTP listener sends `error.description` to the caller. `tenavu-errors` gives an application the
error behaviour of section 3 of the tenavu contract with two lines of XML. This is the first
change of the repository (SW-332); the spike SW-365 showed what the runtime allows.

## What Changes

- A Mule 4 extension, XML prefix `tenavu-errors`, that ships a global error handler and a
  stand-alone `on-error` in `tenavu/errors.xml`.
- The response of section 3 for every handled error: the default table, the application's table and
  company catalogs, retries, composite errors, problems passed up from a trusted base,
  `Retry-After`, and the application's own `raise-error` message.
- The minimal `error` event of section 3, one for each failure.
- The conformance vectors of `tenavu-contract` for errors and for the data floor run in this
  repository, from commit `0b4cb8c`.
- The build and CI of the repository.

## Out of Scope

- `tenavu/errors-with-logger.xml`, the handler that hands the problem to `tenavu-logger`: the logger
  cannot receive a problem yet (SW-367). It is the next change, and with it the fields only the
  logger writes (`exception.message`, causes in the log, `tenavu.upstream.body`) and the warning for
  the wrong file imported.
- The Salesforce composite with status 200 and the outcome `partial` (SW-325).
- `tenavu-audit`; retry, circuit breaker, notification, DLQ, translation and business rules.
- A company data policy (`tenavu/policy.yaml`): this connector applies only the floor to the
  response, and the floor and neutral detectors to its event.
- The business key in the minimal event: the contract does not give the error connector one.
- Any publication or release (the family is released together).

## Implicit requirements

- **Errors and invalid input:** an invalid table or property stops the deployment; the handling
  itself never fails (requirements in `error-handling` and `error-response`).
- **Limits:** at most 20 causes (contract); the memory of handled failures is bounded.
- **Repetition and idempotency:** one event for a failure handled twice.
- **Concurrency:** concurrent failures do not share problems or events.
- **Security:** nothing of an error's text, of a called system or of a database reaches the response
  except what section 3 allows.
- **Logs and observability:** the `error-event` capability.

## Capabilities

### New Capabilities

- `error-handling`: what an application adds and configures to use the connector.
- `error-response`: the status, headers and problem a failure gets.
- `error-event`: the `error` event written for a failure.

### Modified Capabilities

None.

## Impact

A new artifact, `com.tenavu:tenavu-errors-connector`, not published. Minimum runtime Mule 4.9,
Java 17. Public names fixed here: prefix `tenavu-errors`, `tenavu/errors.xml`, the handler
`tenavu-errors`, the `on-error` `tenavu-errors-on-error`, the operation `tenavu-errors:handle`, the configuration
`tenavu-errors-config`, the Java package `com.tenavu.errors`, and the variables of the spec.

## Questions for the approver

1. **The logger file waits for SW-367.** Until then an application with `tenavu-logger` gets the
   minimal event from this connector. Recommended: accept, and do SW-367 next. The other way is to
   do SW-367 first and ship both files here.
2. **No business key in the minimal event,** although the spike recommended a parameter: the contract
   does not list it, and honouring its data rules needs the company's policy packs. With the logger
   the key is there. Recommended: accept.
3. **A type changed on the way up** (`error-mapping` on a `flow-ref`): the one event describes the
   first handling, so it can differ from what the caller got. Recommended: accept as a limit; the
   other way needs a contract change allowing a second event.
4. **Retries and composites with private flows** write one event per attempt or route, plus the
   composite's. Recommended: accept: each is a failure that happened.
5. **A trusted base that does not end in `/` or `:`** stops the deployment. Recommended: yes.
6. **Variable names** `tenavuErrorStatus`, `tenavuErrorBody`, `tenavuErrorHeaders`,
   `tenavuErrorList`: they cannot change after publication.
7. **An error type that looks like a secret** (`TOKEN:EXPIRED`): the data floor masks it and the
   event schema requires a type. Recommended: write `MULE:UNKNOWN` and record it, with one line in
   `tenavu-contract` before the build (a gap of the contract).

## Documentation

`README.md` (installing, the listener block, APIkit, the tables, limits: no own `error` log beside the
shipped handler, `tenavuErrorList` stays set after an `on-error-continue`), `docs/limits.md`,
`AGENTS.md` (build and CI lines); vault `10-personal/projects/mulesoft/tenavu/` (status note).
