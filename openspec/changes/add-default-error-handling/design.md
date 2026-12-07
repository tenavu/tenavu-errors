## Context

Observed in the spike SW-365 on Mule CE 4.9.0 (vault note
`evidence/spike-tenavu-errors-handler-2026-12-07.md`): a plugin can ship a handler XML that the
application imports; shipping `<configuration>` collides with the application's; the listener takes
status and body only from `http:error-response`; the default handler runs again in the caller of a
failed referenced flow with the same `error.cause`; composite children and suppressed errors are
readable from Java and DataWeave; plugins are isolated from each other.

## Decisions

**The behaviour is one Java operation, the XML only wires it.** `tenavu-errors:handle` receives the
error and returns the problem with status and headers; the shipped XML sets the three variables.
Rejected: DataWeave in the shipped XML (the table, catalogs, vectors and floor would be untestable
and slow, and a failing expression leaks into the response).

**A shipped global configuration element** in `tenavu/errors.xml` loads and checks properties and
tables, so a bad file stops the deployment. Rejected: loading on first failure.

**Handled failures are remembered by the identity of `error.cause`** in a bounded, weakly
referenced map. Rejected: a variable (not carried back from every scope) and the correlation id
(shared by different executions, which the contract forbids for the business key).

**The floor detectors and the event writer are copied from `tenavu-logger`,** kept honest by the
contract's vectors and schema. Rejected: a shared jar (a fourth artifact to publish and version for
two classes of detectors) and calling the logger (isolated plugins).

## Risks, to prove before the code that depends on them

Not verified by the spike: telling a `raise-error` from a component with an `error-mapping`; telling
whether the execution came in over HTTP from a private flow's first handling; the `Content-Type`
that reaches the listener from the variable; errors raised by a source; queue consumers; whether `error.cause` stays the same
instance through an APIkit router and between an attempt and `suppressedErrors`. Task 1 tries the
first three and these two. If one cannot be done, the spec changes before the build goes on.
