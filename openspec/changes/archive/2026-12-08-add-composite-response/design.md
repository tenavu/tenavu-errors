# Design

**A sub-request is decided as a called system's response with that status**, with the existing
`Decision`: status rows, the default table, `ANY`. Error type rows cannot match (there is no Mule
error), there is no trusted problem and no `Retry-After`.

**The application passes the parsed or JSON body**, so the connector depends on no Salesforce or
HTTP connector and works with either.

**Rejected: a cause's `route` instead of `referenceId`.** The position is not what the application
named; the contract change is small. `route` is not written.

**Proposed contract rule** (section 3, "Composite responses"):

> A Salesforce `/composite` response (`compositeResponse`) answers 200 while sub-requests fail. A
> sub-request failed when its `httpStatusCode` is neither 2xx nor 304. The outcome is `partial`
> when any failed, also when all did, otherwise `success`. Each failed one is a cause, in response
> order, decided as a called system's response with that status, with no trusted problem and no
> `Retry-After`: `type`, `title`, `status`, `detail`, `code`, the application's own `origin`, and
> `referenceId` when it is a non-empty string, as the floor detectors leave it. At most 20; the rest are
> counted. A cause also has `upstreamCode`: the `errorCode` of the first item of the sub-request's
> body, when that body is an array and the value is 1 to 80 ASCII letters, digits or `_`. Nothing
> else of a sub-request's body or headers is taken: it is the third exception to the floor. The
> statuses as answered are what the logger's category reads. An `upstreamCode` that a floor detector
> would change is left out (in the log, one that any detector in effect would change).

**`upstreamCode`, not `code`:** `code` is the company's own, from its table; both are kept.

**The result says `causesOmitted`**, as Java members are named, always present (0 when none);
`causes_omitted` stays the problem's member.

**Not verified:** the response shape comes from `audit-logging-lib`'s `CompositeErrors` and search
summaries of Salesforce's pages, not from a real org.
