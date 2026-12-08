# Design

**A sub-request is decided as a called system's response with that status**, with the existing
`Decision`: status rows, the default table, `ANY`. Error type rows cannot match (there is no Mule
error), there is no trusted problem and no `Retry-After`.

**The application passes the parsed or JSON body**, so the connector depends on no Salesforce or
HTTP connector and works with either.

**Rejected: a cause's `route` instead of `referenceId`.** The position is not what the application
named; the contract change is small. `route` is not written.

**Not verified:** the response shape comes from `audit-logging-lib`'s `CompositeErrors` and search
summaries of Salesforce's pages, not from a real org.
