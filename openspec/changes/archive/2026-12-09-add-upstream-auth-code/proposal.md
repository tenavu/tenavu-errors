# Say that a credential below was refused

## Why

A 401, 403 or 407 from a called system is answered with a generic 500 `internal`, so the layer above
cannot tell a refused credential from any other failure (SW-385, found by the three-layer example).

## What changes

The default row of those statuses has `code: UPSTREAM_AUTH` (tenavu-contract section 3). Nothing else
of the lower body passes up, as before.

## Out of scope

Hiding `code`, `origin` or `causes` from the outermost caller (the contract keeps one object).
