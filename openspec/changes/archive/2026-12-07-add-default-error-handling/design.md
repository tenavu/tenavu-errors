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

## Probe results (task 1.1, Mule CE 4.9.0, a throwaway extension and MUnit run)

All of them can be done, so no requirement changed.

- **`raise-error` or `error-mapping`:** `error.getFailingComponent()` names the location, and
  `ConfigurationComponentLocator.find` of it gives the component's identifier (`raise-error`, or
  `http:request` for a mapped error).
- **HTTP source from a private flow:** an operation cannot read the event's source, but the
  `PROCESS_START` pipeline notification gives `getOriginatingLocation()`, the source. The ids of the
  events of referenced flows and routes are the parent's id plus `_` and digits.
- **Media type at the listener:** a variable set with `application/problem+json` arrives with that
  `Content-Type`. A bare `#[vars.x]` that is unset sends `error.description`, and a failing body
  expression sends DataWeave's message; `output application/problem+json --- vars.x default {...}`
  is right both set and unset.
- **Identity of `error.cause`:** the same instance in a private flow and its caller and through the
  APIkit router; `suppressedErrors[0].cause` of `until-successful` is that of the last attempt; a
  composite's children have the routes' causes and the composite's own is distinct.
  `getSuppressedErrors` is not in the public `Error` API and is read by reflection.

Still not verified: errors raised by a source, and queue consumers.
