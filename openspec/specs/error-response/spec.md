# error-response Specification

## Purpose
The status, headers and RFC 9457 problem a failure gets, as section 3 of the tenavu contract defines them.

## Requirements

### Requirement: The error table of the contract
The status, `type`, `title`, `detail` and `code` of a handled failure SHALL be those of section 3 of the contract at commit `7aef2d8`: both default tables, retries, the lookup order over the application's table and company catalogs, slugs, titles, default details, `correlationId` and `origin`. Every case of `vectors/errors/` SHALL pass.

#### Scenario: Vectors
- **WHEN** the vectors of `vectors/errors/` run against the connector
- **THEN** every case gives the expected response

#### Scenario: Called system
- **WHEN** an `http:request` gets 404 and then, in another request, 401
- **THEN** the caller gets 404 `not-found` and 500 `internal` with `code` `UPSTREAM_AUTH`

#### Scenario: Retried error
- **WHEN** `until-successful` exhausts its retries on a 404
- **THEN** the caller gets 404

#### Scenario: APIkit
- **WHEN** an APIkit application whose main flow has no handler of its own receives an unknown path
- **THEN** the caller gets 404 `not-found`

### Requirement: Composite errors
A `MULE:COMPOSITE_ROUTING` failure SHALL be decided from its children at any depth, with `causes` and `causes_omitted`, as section 3, composite errors. `route` is the child's index in its nearest composite.

#### Scenario: Same status
- **WHEN** two routes of a `scatter-gather` get 404 and a third succeeds
- **THEN** the caller gets 404 with two causes whose `route` are the failed routes

#### Scenario: Different statuses
- **WHEN** one route gets 404 and another times out
- **THEN** the status is that of the `ANY` row and `causes` has 404 and 504

#### Scenario: Too many
- **WHEN** a `parallel-foreach` has 25 failed elements
- **THEN** `causes` has 20 and `causes_omitted` is 5

### Requirement: Retry-After
`Retry-After` of a received 429 or 503 SHALL be sent whenever the answer is 429 or 503, whatever row decided and whether or not the called system is trusted (section 3). Only delta-seconds (1 to 10 digits) or a valid HTTP-date is sent; any other value is dropped. A composite sends none.

#### Scenario: Retry-After
- **WHEN** a called system answers 429 with `Retry-After: 30`
- **THEN** the caller gets 503 with `Retry-After: 30`

#### Scenario: Composite
- **WHEN** two routes get 503 with different `Retry-After` values
- **THEN** the caller gets 503 without `Retry-After`

#### Scenario: Malformed Retry-After
- **WHEN** a called system answers 503 with `Retry-After: soon`
- **THEN** the caller gets 503 without `Retry-After`

#### Scenario: Other status
- **WHEN** an application row answers that 429 with 500
- **THEN** there is no `Retry-After`

### Requirement: Passed-up problems
Members of a called system's problem SHALL pass up only as section 3 says: from a trusted base, whole when the status does not change, `code` and `origin` alone when it does, nothing after 401, 403 or 407. An invalid `type` means nothing passes up. Every response SHALL be valid against `schemas/problem.schema.json`.

#### Scenario: Trusted problem
- **WHEN** a called system answers 409 with a problem whose type is under a trusted base
- **THEN** the caller gets its `type`, `title`, `detail`, `code` and `origin`

#### Scenario: Untrusted problem
- **WHEN** the same problem comes from a base that is not listed
- **THEN** nothing of its body is in the response

### Requirement: Members of a passed-up problem
Each member SHALL be taken only when present and valid against its definition in that schema (`format` is not asserted), `errors` and `causes` judged whole: one invalid item or more than 20 causes drops the member, and `causes_omitted` goes with `causes`. For a member not taken, `title` is the table's, `code` the row's and `origin` the connector's own; `detail`, `errors` and `causes` are left out.

#### Scenario: Invalid lower member
- **WHEN** a trusted 409 problem has 25 `causes`
- **THEN** the answer has no `causes` and the other members of that problem

### Requirement: Nothing else of the error reaches the response
The response SHALL hold no description, stack trace or upstream body, except as section 3 allows: a trusted problem, and the description of the application's own `raise-error`, on which the floor detectors of section 2 run. Each string case of `vectors/masking/floor.json` that depends only on floor detectors SHALL give its expected text when run as that message.

#### Scenario: raise-error message
- **WHEN** a `raise-error` has type `ORDERS:CLOSED` and description `The order is closed`
- **THEN** `detail` is `The order is closed`

#### Scenario: Secret in the message
- **WHEN** that description holds a bearer token
- **THEN** the token is not in the response

#### Scenario: Mapped type
- **WHEN** an `error-mapping` gives `ORDERS:LOOKUP` to a database error
- **THEN** `detail` is the row's or the default, and holds nothing of the database's message
