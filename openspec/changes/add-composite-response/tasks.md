# Tasks

## 1. Contract

- [ ] 1.1 In `tenavu-contract`: the rule, `referenceId` in both schemas, vectors; merged. Verify:
  its `scripts/check.py` and CI.
- [ ] 1.2 Move the pin and the spec references. Verify:
  `scripts/contract-files.sh check <tenavu-contract checkout>`, and the new vectors run in
  `CompositeResponseVectorsTest` (unit).

## 2. Operation

- [ ] 2.1 The reading and the decision, with `CompositeResponseTest` (unit): All succeeded, Rolled
  back, Empty, Table, Application row, Too many, Salesforce message, Other body, Broken item.
- [ ] 2.2 `read-composite` and its error type, with `src/test/munit/composite-test-suite.xml`
  (MUnit): JSON response, Parsed response, and the error type of Other body. Verify:
  `mvn clean verify`.

## 3. Documentation

- [ ] 3.1 `README.md` and `docs/limits.md`; the README snippet runs in `ReadmeSnippetsTest`
  (unit). Verify: `mvn clean verify` and `openspec validate --all --strict`.
