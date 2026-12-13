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

- `upstreamCode` is given only when Salesforce's `errorCode` is 1 to 80 letters, digits or `_` and holds nothing
  that is masked. Otherwise the cause comes without it.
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
- What that step is worth, on three applications that call each other, with
  `tenavu/errors-with-logger.xml`, as the median of the first failure after a start:

  | Where | without it | with it |
  |---|---|---|
  | CloudHub 2.0, Mule 4.9.17, 0.1 vCore each, five starts | 915 ms (769 to 1,469) | 544 ms (369 to 792) |
  | Mule CE 4.9.0, 0.5 CPU each, on a laptop with other work on it, six starts | 518 ms (288 to 765) | 133 ms (92 to 223) |

  The second failure took the same with and without it: about 130 ms on CloudHub and 49 ms on CE. On
  CloudHub, copies of these applications without the connectors, cut down to the order's path, took
  155 and 50 ms. The failure came after
  three successful requests on CloudHub and two on CE. More in the
  [performance page of `tenavu-logger`](https://github.com/tenavu/tenavu-logger/blob/main/docs/performance.md#across-three-applications).
  Not measured: `tenavu/errors.xml`, a failure as the first request, the gain with more CPU, and the
  time added to the deployment.
- A `RETRY_EXHAUSTED` that has its own table row and wraps a composite or another retry is decided
  with that inner error as a single one, so the answer has no `causes` (read in the code, not tested).

## Where it ran

- In this repository's tests: Mule CE 4.9.0, in MUnit.
- By hand on CloudHub 2.0, Mule 4.9.17 and Java 17:
  [tenavu-examples](https://github.com/tenavu/tenavu-examples), on 13 December 2026, with a declined payment, a
  timeout, a failure of the called system and an amount over the limit; and the 12 scenarios of the three APIs of
  [tenavu-tests/layers](https://github.com/tenavu/tenavu-tests/tree/main/layers), on 10 December 2026,
  and the same three APIs again on 13 December 2026, for the times of the first failure above.
- By hand on CloudHub 2.0, Mule 4.13.2: one application and one failure, a 401 of the called system.

## Not verified

- `read-composite` was not run against a Salesforce organisation: its tests use made-up responses.
- This repository's build runs no whole application: that a runtime deploys with no table and next to the
  application's own `<configuration>` settings, refuses to deploy on a wrong table or a missing
  property, and reads a catalog from a company's jar, is checked in
  [`tenavu-tests`](https://github.com/tenavu/tenavu-tests), on demand.
- `tenavu/errors-with-logger.xml` in a running application is not tested by this repository's build,
  which has no `tenavu-logger`: those scenarios run in
  [`tenavu-tests`](https://github.com/tenavu/tenavu-tests), on demand.
- No Mule version other than 4.9.0, 4.9.17 and 4.13.2, and no enterprise runtime outside CloudHub 2.0.
- No enterprise module, such as `ee:transform`, batch or cache.
- Errors raised by a source, and flows that start from a topic.
- The status of a called system, suppressed errors and composite children are read through methods
  the runtime's public API does not declare. They are tested on 4.9.0; another runtime could change
  them, and the table would then decide without them.
