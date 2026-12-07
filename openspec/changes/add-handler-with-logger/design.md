# Design

**How the connector knows who writes the event.** Contract section 3 says the connector's
configuration says it: `loggerWritesEvent="true"` in the configuration of the new file. Detecting
the logger instead was rejected (SW-365 spike, section 4): present does not mean that something
writes the event. Detection (an extension named `Tenavu Logger` in
`ExtensionManager.getExtensions()`) only drives the warning.

**The result members.** The card left `http` as a placeholder. `answersHttp` reads as what it
says; `firstHandling` says which handling writes, not whether the logger did.

**Same global names in both files.** Flows and APIkit use `on-error ref="tenavu-errors-on-error"`
whichever file is imported.

**The call.** The three variables are set first. The call is in a `try` with
`on-error-continue logException="false"` whose core `logger` (level `WARN`, category
`com.tenavu.errors`) writes `tenavu-errors: the error event could not be handed to tenavu-logger`, so a failing call cannot become a new
error that changes the answer. `level` and `error` of the logger are left at their defaults:

```xml
<tenavu-logger:log tracePoint="error" message="#['Error handled']"
    problem="#[vars.tenavuErrorResult.body]"
    status="#[if (vars.tenavuErrorResult.answersHttp) vars.tenavuErrorResult.status else null]"/>
```

**The logger in the tests.** It is not published (ADR-009). One invoker setup project, run before
the others, clones the public repository at the full commit `5dc707f2a867416aaff9541ab6c1deefe8a41742`,
sets its version to `0.0.0-5dc707f` (so no logger SNAPSHOT built by hand is replaced), and installs it
without its tests, with this repository's `.mvn/settings.xml` as user and global settings (public
repositories, no credential). No workflow change, and the same command locally and in CI. Rejected:
expecting a local `mvn install` (CI would fail), and a CI step (changes `tenavu/.github`). These
applications run with `-Pintegration` only, not on every pull request: the pull request records the
local run and a manual run of the integration job on the branch.
