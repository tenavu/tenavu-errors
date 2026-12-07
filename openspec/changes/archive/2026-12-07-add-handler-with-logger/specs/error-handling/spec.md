## ADDED Requirements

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
