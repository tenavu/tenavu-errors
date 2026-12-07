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

### Requirement: Shipped handler for tenavu-logger
The plugin SHALL ship `tenavu/errors-with-logger.xml`, with the same global names, variables and propagation as `tenavu/errors.xml` and no `<configuration>`. Its configuration SHALL set `loggerWritesEvent="true"`. After setting the three variables it SHALL call `tenavu-logger:log` as "Event written by the logger" says. The plugin SHALL NOT depend on the logger.

#### Scenario: Import with the logger
- **WHEN** an application with `tenavu-logger` imports the file, names `tenavu-errors` as default handler and a request fails
- **THEN** the caller gets the same status, headers and problem as with `tenavu/errors.xml`, and no warning names `tenavu/errors-with-logger.xml`

#### Scenario: Last item of a flow's handler
- **WHEN** a flow's own handler ends with `on-error ref="tenavu-errors-on-error"` and another error is raised
- **THEN** that error is answered and logged as by the default handler

#### Scenario: Without the logger
- **WHEN** an application without `tenavu-logger` imports the file
- **THEN** it does not build or deploy, and the log names `tenavu-logger`

### Requirement: Result of handle
Besides `status`, `body` and `headers`, the result of `tenavu-errors:handle` SHALL hold `answersHttp`, true when the execution came in through an HTTP source (section 3's flow that answers over HTTP), and `firstHandling`, true when this handling is the one that writes the failure's event under "One event for each failure".

#### Scenario: Result in a private flow and its caller
- **WHEN** a failure in a private flow of an HTTP listener is handled there and in the caller
- **THEN** both results have `answersHttp` true, and only the first has `firstHandling` true

#### Scenario: No HTTP source
- **WHEN** the flow was started by a scheduler
- **THEN** `answersHttp` is false

#### Scenario: First handling unknown
- **WHEN** the decision, or what identifies the failure, cannot be read (a fault injected in a unit test) with `loggerWritesEvent` true
- **THEN** `firstHandling` is true

### Requirement: When first handling cannot be known
When what identifies the failure cannot be read or remembered, `firstHandling` SHALL be true: a second event is better than none. A failed decision (500 `internal`) follows the same rules as any other.

#### Scenario: Handling breaks with the logger
- **WHEN** deciding throws with `loggerWritesEvent` true
- **THEN** the result is 500 `internal` with `firstHandling` true

### Requirement: Warning for the file without the logger
When the application has `tenavu-logger` and a configuration has `loggerWritesEvent` false, the default, the connector SHALL write one warning at deployment that names `tenavu/errors-with-logger.xml`. The application SHALL still deploy.

#### Scenario: Wrong file
- **WHEN** an application with `tenavu-logger` imports `tenavu/errors.xml`
- **THEN** it deploys and the log holds that warning once

#### Scenario: No logger
- **WHEN** an application without `tenavu-logger` imports `tenavu/errors.xml`
- **THEN** the log holds no such warning

### Requirement: Warning for the flag without the logger
`loggerWritesEvent` SHALL be a fixed `true` or `false`, with no expression. When it is true and the application has no `tenavu-logger`, the connector SHALL write one warning at deployment saying that no `error` event will be written. The application SHALL still deploy.

#### Scenario: Flag without the logger
- **WHEN** an application without `tenavu-logger` declares its own configuration with `loggerWritesEvent="true"`
- **THEN** it deploys and the log holds that warning once
