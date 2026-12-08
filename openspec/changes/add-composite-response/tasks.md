# Tasks

## 1. Contract

- [x] 1.1 In `tenavu-contract`: the rule, `referenceId` and `upstreamCode` in both schemas, vectors; merged. Verify:
  its `scripts/check.py` and CI.
- [x] 1.2 Move the pin; add a MODIFIED delta of `error-response` with the new commit, and name it
  in `composite-response`. Verify:
  `scripts/contract-files.sh check <tenavu-contract checkout>`, and the new vectors run in
  `CompositeResponseVectorsTest` (unit).

## 2. Operation

- [x] 2.1 The reading and the decision, with `CompositeResponseTest` (unit): All succeeded, Rolled
  back, Table, Application row, Unusable referenceId, Secret as referenceId, Too many, Salesforce error, Not a code, Other body,
  Broken item, No leak in the error; each cause validated against the contract's schema.
- [x] 2.2 `read-composite` and its error type, with `src/test/munit/composite-test-suite.xml`
  (MUnit): JSON response, Parsed response, All failed, and the error type of Other body. No log line holds by
  construction: `CompositeResponse` takes no logger. Verify:
  `mvn clean verify`.

- [x] 2.3 The passed-up `causes` accept the new members, with `DecisionTest` (unit): Passed up,
  Invalid code.

## 3. Documentation

- [x] 3.1 `README.md` and `docs/limits.md`; the README snippet runs in `ReadmeSnippetsTest`
  (unit). Verify: `mvn clean verify` and `openspec validate --all --strict`.
