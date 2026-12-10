# composite-response Specification

## Purpose
Reading the failed sub-requests of a Salesforce composite response that answered 200, without raising an error.

## Requirements

### Requirement: The operation
`tenavu-errors:read-composite` SHALL take the connector's configuration and `response` (default `#[payload]`) and return `outcome`, `causes`, `causesOmitted` and `failedStatuses`, to `target` when set. `response` is an object with a `compositeResponse` array, parsed, or JSON as text, bytes or a stream, whatever its media type.

#### Scenario: JSON response
- **WHEN** the payload is a JSON response with one sub-request of 201 and one of 400, and `target` is set
- **THEN** the target has one cause and the payload and other variables are unchanged

#### Scenario: Parsed response
- **WHEN** `response` is the same content already parsed
- **THEN** the result is the same

### Requirement: Only a reading
The operation SHALL raise nothing for failed sub-requests and write no event or log line.

#### Scenario: All failed
- **WHEN** every sub-request failed
- **THEN** the flow goes on and nothing is logged

### Requirement: Failed sub-requests and causes
`outcome`, `causes` and `causesOmitted` SHALL follow section 3, composite responses, of the contract at commit `e32d8f5`. `failedStatuses` SHALL hold the status of every failed sub-request, as answered, in response order. Each cause SHALL be valid against `causes` in `schemas/problem.schema.json`. The new vectors SHALL pass.

#### Scenario: All succeeded
- **WHEN** the statuses are 200, 201 and 304, or `compositeResponse` is empty
- **THEN** `outcome` is `success`, `causes` and `failedStatuses` are empty and `causesOmitted` is 0

#### Scenario: Rolled back
- **WHEN** an `allOrNone` response has every sub-request at 400
- **THEN** `outcome` is `partial`

#### Scenario: Table
- **WHEN** a sub-request `create-order` answers 401
- **THEN** its cause is 500 `internal` with `code` `UPSTREAM_AUTH` and `referenceId` `create-order`, and `failedStatuses` is `[401]`

#### Scenario: Application row
- **WHEN** the application's table has a row for `400`
- **THEN** a failed 400 sub-request has that row's slug, title and code

#### Scenario: Unusable referenceId
- **WHEN** a failed sub-request's `referenceId` is a number
- **THEN** its cause has none

#### Scenario: Secret as referenceId
- **WHEN** a failed sub-request's `referenceId` holds a bearer token
- **THEN** the token is not in the cause

#### Scenario: Too many
- **WHEN** 23 sub-requests failed
- **THEN** there are 20 causes, `causesOmitted` is 3 and `failedStatuses` has 23

### Requirement: Nothing else of a sub-request's content
Of a sub-request's `body` and `httpHeaders` the result SHALL hold only the cause's `upstreamCode`, as section 3, composite responses.

#### Scenario: Salesforce error
- **WHEN** a failed sub-request's body is `[{"errorCode": "PROCESSING_HALTED", "message": ...}]`, the message holding a record's values, and it has a `Retry-After` header
- **THEN** the cause has `upstreamCode` `PROCESSING_HALTED` and neither the message nor the header is in the result

#### Scenario: Not a code
- **WHEN** the `errorCode` is a sentence, or the body is not an array
- **THEN** the cause has no `upstreamCode`

### Requirement: Not a composite response
The operation SHALL fail with `TENAVU-ERRORS:INVALID_COMPOSITE` when `response` is not an object with a `compositeResponse` array, or an item has no `httpStatusCode` that is a whole number from 100 to 599 (text is not). The error SHALL repeat nothing of the response.

#### Scenario: Other body
- **WHEN** `response` is a Salesforce error array, text that is not JSON, or null
- **THEN** the operation fails with `TENAVU-ERRORS:INVALID_COMPOSITE`

#### Scenario: Broken item
- **WHEN** one item has no `httpStatusCode`
- **THEN** the operation fails and returns no partial result

#### Scenario: No leak in the error
- **WHEN** the broken item's neighbour has a body with a record's values
- **THEN** the error's description holds none of them

### Requirement: Passed-up causes with the new members
A trusted problem's `causes` that hold `referenceId` or `upstreamCode`, valid against `schemas/problem.schema.json`, SHALL pass up whole as section 3 says.

#### Scenario: Passed up
- **WHEN** a trusted 400 problem has a cause with `referenceId` and `upstreamCode`
- **THEN** the answer has that cause

#### Scenario: Invalid code
- **WHEN** that cause's `upstreamCode` is a sentence
- **THEN** the answer has no `causes`
