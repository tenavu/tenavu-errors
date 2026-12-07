# Limits

## What the connector does not do

- No handler that hands the problem to `tenavu-logger`: an application with the logger still gets
  the minimal event from this connector. So there is no `exception.message`, causes or upstream body
  in the log.
- No company data policy (`tenavu/policy.yaml`): the response gets the floor detectors, the event
  the floor and neutral ones.
- No business key in the event.
- No retry, circuit breaker, notification, dead letter queue or translation.

## How it behaves at the edges

- A called system's body is read only when it is text, bytes or a repeatable stream, and up to
  1 MiB. Otherwise nothing of it passes up and the table decides.
- A type changed on the way up (an `error-mapping` on a `flow-ref`): the one event describes the
  first handling, so it can differ from what the caller got.
- Retries and composite errors with private flows write one event for each attempt or route handled,
  plus the composite's.
- The memory of handled failures holds 10000; a later handling of a dropped one writes again.
- `http.response.status_code` is written when the execution came in through an HTTP source, which the
  connector learns from the runtime's pipeline notifications. An application that turns them off
  would get events without the field (not tried).
- The connector remembers a bounded number of running HTTP executions. One still running after about
  50,000 later starts may be forgotten, and its event then has no `http.response.status_code`.
- A `RETRY_EXHAUSTED` that has its own table row and wraps a composite or another retry is decided
  with that inner error as a single one, so the answer has no `causes` (read in the code, not tested).

## Not verified

- Anything on an enterprise runtime or module, and CloudHub: the build and tests run on Mule CE
  4.9.0 only, and no later runtime was tried.
- Errors raised by a source, and flows that consume a queue or a topic.
- The status of a called system, suppressed errors and composite children are read through methods
  the runtime's public API does not declare. They are tested on 4.9.0; another runtime could change
  them, and the table would then decide without them.
