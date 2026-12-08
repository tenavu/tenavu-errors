## Purpose
Reading the failed sub-requests of a Salesforce composite response that answered 200, without raising an error.

## ADDED Requirements

### Requirement: The operation
`tenavu-errors:read-composite` SHALL take `response` (default `#[payload]`), a parsed or JSON object with a `compositeResponse` array, and return `outcome`, `causes`, `causesOmitted` and `failedStatuses`. It SHALL raise nothing for failed sub-requests, write no event or log line, and leave the payload and variables as they were.

#### Scenario: JSON response
- **WHEN** the payload is a JSON response with one sub-request of 201 and one of 400
- **THEN** the result has one cause and the flow goes on with the same payload

#### Scenario: Parsed response
- **WHEN** `response` is the same content already parsed
- **THEN** the result is the same

### Requirement: Outcome of a composite response
A sub-request SHALL be failed when its `httpStatusCode` is neither 2xx nor 304. `outcome` SHALL be `success` when none failed, `partial` when some failed and some did not, and `failure` when all failed. `failedStatuses` SHALL hold the status of every failed sub-request, as answered, in response order.

#### Scenario: All succeeded
- **WHEN** the statuses are 200, 201 and 304
- **THEN** `outcome` is `success` and `causes` and `failedStatuses` are empty

#### Scenario: Rolled back
- **WHEN** an `allOrNone` response has every sub-request at 400
- **THEN** `outcome` is `failure`

#### Scenario: Empty
- **WHEN** `compositeResponse` is empty
- **THEN** `outcome` is `success`

### Requirement: Causes by referenceId
Each failed sub-request SHALL give one cause, in response order, as section 3, composite responses: `type`, `title`, `status`, `detail`, `code` and `origin` from the error table for that status, and its `referenceId` when it is a non-empty string, after the floor detectors. At most 20; `causesOmitted` counts the rest, and is 0 otherwise.

#### Scenario: Table
- **WHEN** a sub-request `create-order` answers 401
- **THEN** its cause is 500 `internal` with `referenceId` `create-order`, and `failedStatuses` is `[401]`

#### Scenario: Application row
- **WHEN** the application's table has a row for `400`
- **THEN** a failed 400 sub-request has that row's slug, title and code

#### Scenario: Too many
- **WHEN** 23 sub-requests failed
- **THEN** there are 20 causes, `causesOmitted` is 3 and `failedStatuses` has 23

### Requirement: Nothing of a sub-request's content
The result SHALL hold nothing of a sub-request's `body` or `httpHeaders`.

#### Scenario: Salesforce message
- **WHEN** a failed sub-request has an `errorCode`, a `message` with a record's values and a `Retry-After` header
- **THEN** none of them is in the result

### Requirement: Not a composite response
The operation SHALL fail with `TENAVU-ERRORS:INVALID_COMPOSITE` when `response` is not an object with a `compositeResponse` array, or an item has no whole `httpStatusCode` from 100 to 599. The error SHALL repeat nothing of the response.

#### Scenario: Other body
- **WHEN** `response` is a Salesforce error array, text that is not JSON, or null
- **THEN** the operation fails with `TENAVU-ERRORS:INVALID_COMPOSITE`

#### Scenario: Broken item
- **WHEN** one item has no `httpStatusCode`
- **THEN** the operation fails and returns no partial result
