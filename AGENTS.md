# tenavu-errors: project context

A Mule 4 extension that handles errors following the tenavu common contract: an RFC 9457 problem
for the caller and an `error` event in the log. Mule developers add it to an application as a Maven
dependency.

## Technology

Stack: Mule 4, Mule SDK for Java, Java 17, Maven, MUnit, GitHub Actions
Standards: none
Delivery: B package (Maven Central, `com.tenavu`)
Model: 2 release PR
Integration branch: `main`
Data: none
Spec: OpenSpec, see openspec/
Tracker: Linear brunosouzas, team SW, label mulesoft
Approver: brunosouzas
Docs: README.md, docs/, AGENTS.md; external: `tenavu/site` `content/docs/{en,pt}/errors/` (brunosouzas), brain vault 10-personal/projects/mulesoft/tenavu/
Article: none

- Build: `mvn clean verify` (Java 17, Maven 3.9)
- Test: `mvn clean verify` and `openspec validate --all --strict`; after moving the contract pin,
  `scripts/contract-files.sh check <tenavu-contract checkout>`
- CI (`.github/workflows/ci.yml`, reusable workflows of `tenavu/.github`): the build, the contract
  copies, `openspec validate` and `actionlint` on every pull request, with no secret, and
  `unit / verify` (profile `unit`)
- Required checks on `main`: `build / verify`, `openspec / validate`, `workflows / lint`. Renaming a
  job changes the ruleset
- Whole-application tests, alone or with `tenavu-logger`, are in `tenavu/tenavu-tests`, run on demand;
  they block no pull request or tag. This repository takes none: no `src/it`
- Run locally: not applicable
- Deliver and verify: docs/release.md. release-please opens the release pull request, its merge makes
  the tag, `release.yml` publishes to Maven Central only when the repository variable
  `MAVEN_CENTRAL_PUBLISH` is true (off until the owner turns it on). SNAPSHOT: docs/snapshot.md

## Rules for this repository

- How to use the connector is on tenavu.com, from `tenavu/site` (`content/docs/`), in English and Portuguese. The
  README points there and does not repeat it. A change that a user must learn has its pull request there too, and a
  release is not done before those docs match it, in both languages.
- The behaviour shared by the family is owned by `tenavu/tenavu-contract`. A spec here
  references it by section and never restates it; a gap in the contract is changed
  there first, in its own pull request.
- The conformance vectors of `tenavu-contract` run in this repository's tests, from a
  pinned commit.
- Open source only: the build and every test run on Mule CE from public repositories, with no
  credential, licence or enterprise artifact. What only an enterprise runtime or module could show is
  listed in docs/limits.md as not verified.
- The version stays `1.0.0-SNAPSHOT` until the release process removes it, tags and deploys to
  Maven Central. The first official version is 1.0.0; no version, tag or release is made to try
  something out. The one exception is `snapshot.yml`: it publishes that SNAPSHOT to the
  Central Portal's snapshot repository by hand, so that `tenavu-examples` and `tenavu-tests` resolve it as they will
  resolve the release, and is off until the owner sets `MAVEN_SNAPSHOT_PUBLISH`. Its deploy step
  passes the settings `setup-java` writes with the Central token; `.mvn/settings.xml` stays without servers.
- Libraries bundled with the connector (compile and runtime scope, transitive ones included) stay at
  their latest versions, and the
  README's "Dependencies" table lists them.
- No `parent` POM shared with the other connectors; repeated CI and release steps are
  reusable workflows in `tenavu/.github`.
- Public names (XML prefix, operations, files an application imports, Java packages, event fields)
  are settled in OpenSpec before the first publication: Maven Central releases cannot be removed.
