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

**Where it is tested.** This repository keeps JUnit and its MUnit application, which has no
logger; it gets no new application in `src/it` and no build of the logger (owner's decision,
2026-12-07: whole-application tests live in a separate project). Here: the Java rules in JUnit, a
JUnit test that reads both shipped files, and in MUnit the two warnings that need no logger. The
scenarios that need the logger run in `tenavu/tenavu-tests`, which builds both connectors from
pinned commits, on demand; it blocks no pull request or tag.
