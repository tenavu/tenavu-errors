# error-handling Specification

## Purpose
What a Mule application adds and configures to have its errors handled by tenavu-errors.

## Requirements

### Requirement: Shipped handler
The plugin SHALL ship `tenavu/errors.xml`, with the global error handler `tenavu-errors` and the stand-alone `on-error-propagate` `tenavu-errors-on-error`. It SHALL hold no `<configuration>` element. An application uses it with an `import` and `defaultErrorHandler-ref`, or with `on-error ref` as the last item of a handler of its own.

#### Scenario: Default handler
- **WHEN** an application imports the file, names `tenavu-errors` as default handler and a flow with no handler fails
- **THEN** the three variables are set and one `error` event is written

#### Scenario: Next to the application's own configuration
- **WHEN** the application also declares its own `<configuration>` with other attributes and the same `defaultErrorHandler-ref`
- **THEN** it deploys

#### Scenario: Last item of a flow's handler
- **WHEN** a flow's handler matches `ORDERS:NOT_FOUND` itself and ends with `on-error ref="tenavu-errors-on-error"`, and another error is raised
- **THEN** that other error is handled by tenavu-errors

### Requirement: What the handler leaves for the listener
The handler SHALL propagate the error and set `vars.tenavuErrorStatus` (a number), `vars.tenavuErrorBody` (the problem, `application/problem+json`) and `vars.tenavuErrorHeaders` (an object, empty when there is no header). These reach a listener's `http:error-response`, also when the failure happened in a referenced flow. The runtime SHALL NOT write its own log block for a failure the handler handles.

#### Scenario: Listener response
- **WHEN** a listener whose `error-response` takes status, headers and body from the three variables receives a request that fails in a private flow
- **THEN** the caller gets that status, `Content-Type: application/problem+json` and the problem, and nothing of the error's description

#### Scenario: No runtime log block
- **WHEN** a database call with a syntax error is handled
- **THEN** no log line holds the statement

### Requirement: Documented listener block
The README's `http:error-response` SHALL fall back, when the variables are unset, to 500 and a fixed `urn:tenavu:problem:internal` problem with the `correlationId`, never to the runtime's default body.

#### Scenario: Unset variables
- **WHEN** a flow's own `on-error-propagate`, without tenavu-errors, handles a failure behind that block
- **THEN** the caller gets 500 with the fixed problem and no description

### Requirement: What the application may pass
When `vars.tenavuErrorList` is set, the problem's `errors` SHALL be its items, each with a text `detail` and, optionally, a text `pointer`, `parameter` or `header`. Other members, and those that are not text, are left out; so is an item with no `detail`; a list left empty gives no `errors`. `errors` passed up from a trusted problem win over the application's list. Nothing else of the application's variables is read.

#### Scenario: Errors given
- **WHEN** a flow sets `tenavuErrorList` to one item with `detail` and `pointer` and raises an error
- **THEN** the problem's `errors` holds that item

#### Scenario: Errors of another shape
- **WHEN** `tenavuErrorList` is a string or an empty list
- **THEN** the problem has no `errors` and the failure is still answered

#### Scenario: Mixed items
- **WHEN** the list has `{detail: a}`, `{detail: b, pointer: 5}` and `{pointer: /x}`
- **THEN** `errors` is `{detail: a}` and `{detail: b}`

#### Scenario: Passed-up errors win
- **WHEN** the list is set and the call fails with a trusted problem, same status, that has `errors`
- **THEN** the problem's `errors` are those of the called system

### Requirement: Properties and tables checked at deployment
`tenavu/errors.yaml` is optional. The deployment SHALL stop, naming the property or file, for: no `tenavu.environment.name`; a wrong `tenavu.api.layer`; a `tenavu.errors.type_base` that is set and is not an absolute URI; a trusted base (list split on commas, spaces and empty entries ignored) not ending in `/` or `:`; or, under section 3, a named catalog that is missing, a cycle, an invalid table or conflicting slugs.

#### Scenario: Invalid table
- **WHEN** `tenavu/errors.yaml` has a row with status 408
- **THEN** the deployment stops and names the file

#### Scenario: Missing environment name
- **WHEN** `tenavu.environment.name` is not set
- **THEN** the deployment stops and names the property

#### Scenario: No table
- **WHEN** the application has no `tenavu/errors.yaml`
- **THEN** it deploys and the default table answers

#### Scenario: Company catalog from a jar
- **WHEN** a dependency holds `tenavu/errors/acme-errors.yaml` and the application's table extends `acme-errors`
- **THEN** its rows decide responses, under the application's own

### Requirement: Handling never fails
A called system's body that cannot be read passes nothing up, and the table still decides. A failure of the decision itself SHALL answer 500 `internal` with the contract's title and default detail, write the event, and warn without repeating any value of the error. The response SHALL never carry text of the handling's own failure.

#### Scenario: Handling breaks
- **WHEN** deciding the response throws (a fault injected in a unit test)
- **THEN** the answer is 500 `internal`, one event has that problem type, and one warning is written; none holds any part of the exception's message

#### Scenario: Unreadable body
- **WHEN** the body of an upstream 404 cannot be read
- **THEN** the caller gets 404 `not-found`
