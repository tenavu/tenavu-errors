# error-event Specification

## Purpose
The one `error` log event of a handled failure: the minimal one tenavu-errors writes, or the one it has tenavu-logger write.

## Requirements

### Requirement: Minimal event
For a handled failure, unless `loggerWritesEvent` is true, the connector SHALL write the minimal event of section 3, "In the log", as one line of JSON to `tenavu.logger.error`, with the severity of that section and `body` `Error handled`, valid against `schemas/log-event.schema.json`. It SHALL carry no description, causes, upstream body or stack trace.

#### Scenario: Server error
- **WHEN** a request fails with 502 after an upstream 500
- **THEN** one ERROR event has `error.type`, the failing processor's location, `tenavu.problem.type` and `http.response.status_code` 502

#### Scenario: Client error
- **WHEN** a request fails with 404 and its row has code `ORD-404`
- **THEN** one WARN event has `tenavu.problem.code` `ORD-404`

#### Scenario: No HTTP response
- **WHEN** the failure is in a flow started by a scheduler
- **THEN** the event has no `http.response.status_code` and its severity follows the table's status

#### Scenario: Database error
- **WHEN** a database call fails with a value in its message
- **THEN** no part of the event holds that value or the statement

### Requirement: Envelope of the minimal event
Beyond section 3's fields the event SHALL hold only `timestamp`, severity, `body`, `service.name`, `service.version` and `tenavu.api.layer` when set, `deployment.environment.name`, `tenavu.contract.version`, `tenavu.correlation_id`, `tenavu.trace_point`, and `tenavu.masked_fields` when something was masked.

#### Scenario: Nothing else
- **WHEN** a failure inside a referenced flow is handled and no version or layer property is set
- **THEN** the event has neither of them and no `tenavu.flow.name`

### Requirement: Event masking
The floor and the neutral detectors SHALL run on the event's attributes as section 2 says for values outside `content` and `payload`, with the cases of `vectors/masking/attributes.json` that need no policy. An `error.type` that masking would change is left out. A masked or left out key is recorded in `tenavu.masked_fields`.

#### Scenario: Error type that looks like a secret
- **WHEN** the failure's type is `TOKEN:EXPIRED`
- **THEN** the event is valid against the schema, has no `error.type` and records `error.type` in `tenavu.masked_fields`

### Requirement: One event for each failure
A failure handled in a referenced flow and again in its callers SHALL be written once, as first handled; the response is decided at each handling. Each retry attempt handled is a failure of its own, and the `RETRY_EXHAUSTED` that wraps a written one writes none. A composite writes its own event besides those of its routes. It remembers at most 10000 handled failures, dropping the eldest; a later handling of a dropped one writes again.

#### Scenario: Private flow and caller
- **WHEN** a private flow fails and the default handler runs there and in the caller
- **THEN** there is one `error` event

#### Scenario: Retries
- **WHEN** `until-successful` with 2 retries calls a private flow that fails each time
- **THEN** there are 3 events and none for `RETRY_EXHAUSTED`

#### Scenario: Composite
- **WHEN** two routes fail in private flows
- **THEN** there are 3 events, one of them for the composite

#### Scenario: APIkit
- **WHEN** an implementation flow and the main flow have no handler and the request fails
- **THEN** there is one event

#### Scenario: Memory full
- **WHEN** 10001 failures are remembered and the first is handled again
- **THEN** it is written again

#### Scenario: Concurrent failures
- **WHEN** 50 requests fail at the same time with the same type and correlation id
- **THEN** there are 50 events

### Requirement: Event written by the logger
With `loggerWritesEvent` true the connector SHALL write no event. `tenavu/errors-with-logger.xml` SHALL call `tenavu-logger:log`, only when `firstHandling` is true, with `tracePoint` `error`, message `Error handled`, `problem` the answered body and `status` the answered status when `answersHttp` is true, otherwise null. Each failure then has one `error` event, the logger's, as section 3, "In the log", says.

#### Scenario: One event with the problem
- **WHEN** a request fails with a `raise-error` of the application, in a private flow
- **THEN** there is exactly one `error` event, with `tenavu.problem.type`, `exception.message` and `http.response.status_code`, and none from the minimal event

#### Scenario: Called system's error
- **WHEN** a called system answers 500 with a JSON body
- **THEN** the one event is `ERROR` and has `tenavu.upstream.body`

#### Scenario: Client error with the logger
- **WHEN** a request fails with 404
- **THEN** the one event is `WARN`

#### Scenario: No HTTP response with the logger
- **WHEN** the failure is in a flow with no HTTP source that has `vars.httpStatus` set
- **THEN** the one event has no `http.response.status_code`

#### Scenario: Database error with the logger
- **WHEN** a database call with a syntax error is handled
- **THEN** the one event has no `exception.message` and no log line holds the statement

#### Scenario: Retries and composite
- **WHEN** `until-successful` with 2 retries calls a failing private flow, and in another request two `scatter-gather` routes fail in private flows
- **THEN** each gives 3 events, as with the minimal event

### Requirement: A failing logger call
A failure of the logger's call SHALL NOT change the answer or the propagated error. The handler SHALL write one warning with fixed text, with nothing of either error.

#### Scenario: Logger fails
- **WHEN** the call to the logger raises an error (mocked) while a 404 raised in a private flow is handled
- **THEN** the caller gets the 404 problem, the logger is called once, and the log holds the warning, with nothing of either error
