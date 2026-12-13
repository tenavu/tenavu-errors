# Limits

## What the connector does not do

- With `tenavu/errors.xml` the log has no `exception.message`, causes or upstream body: only
  `tenavu/errors-with-logger.xml` gives them, through `tenavu-logger`.
- No company data policy (`tenavu/policy.yaml`): the response gets the floor detectors, the event
  the floor and neutral ones.
- No business key in the event.
- No retry, circuit breaker, notification, dead letter queue or translation.
- Of Salesforce's composite resources only `/composite` is read: not `graph`, `batch`, `sobjects`
  or `tree`. The causes it gives are not put in the problem of a later error.

## How it behaves at the edges

- `read-composite` reads the whole response into memory, and consumes a non-repeatable stream.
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
- The first failure after a start takes longer than the next ones: the runtime, the handler and the
  loggers use their error path for the first time. At the deployment the connector loads its JSON
  library and decides one made-up failure, which it neither logs nor counts; reading the Mule error is
  left to the first failure. If this step fails, one warning is written and the application deploys.
- What that step is worth, as an indication: on three applications that call each other (Mule CE
  4.9.0, 0.5 CPU each, `tenavu/errors-with-logger.xml`, six starts on each side, two successful requests
  before the failure), the first failure took a median of 195 ms (103 to 248), against 277 ms (189 to
  706) without it, and the second one about 55 ms on both sides. Measured on an earlier build of the
  step, which loads the same JSON classes. Not measured: `tenavu/errors.xml`, a failure as the first
  request, and the time added to the deployment.
- A `RETRY_EXHAUSTED` that has its own table row and wraps a composite or another retry is decided
  with that inner error as a single one, so the answer has no `causes` (read in the code, not tested).

## Not verified

- `read-composite` was not run against a Salesforce organisation: its tests use made-up responses.
- This repository's build runs no whole application: that a runtime deploys with no table and next to the
  application's own `<configuration>` settings, refuses to deploy on a wrong table or a missing
  property, and reads a catalog from a company's jar, is checked in
  [`tenavu-tests`](https://github.com/tenavu/tenavu-tests), on demand.
- `tenavu/errors-with-logger.xml` in a running application is not tested by this repository's build,
  which has no `tenavu-logger`: those scenarios run in
  [`tenavu-tests`](https://github.com/tenavu/tenavu-tests), on demand.
- Anything on an enterprise runtime or module, and CloudHub: the build and tests run on Mule CE
  4.9.0 only, and no later runtime was tried.
- Errors raised by a source, and flows that consume a queue or a topic.
- The status of a called system, suppressed errors and composite children are read through methods
  the runtime's public API does not declare. They are tested on 4.9.0; another runtime could change
  them, and the table would then decide without them.
