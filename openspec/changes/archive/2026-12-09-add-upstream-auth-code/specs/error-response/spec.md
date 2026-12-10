## MODIFIED Requirements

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
