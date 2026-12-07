# Design

**How the connector knows who writes the event.** Contract section 3 says the connector's
configuration says it: `loggerWritesEvent="true"` in the configuration of the new file. Detecting
the logger instead was rejected (ADR-008): present does not mean that something writes the event.
Detection (`ExtensionManager.getExtensions()`, seen in the SW-365 spike) only drives the warning.

**Same global names in both files.** Flows and APIkit use `on-error ref="tenavu-errors-on-error"`
whichever file is imported.

**Order in the handler.** The three variables are set first, then the logger is called, so the
answer never depends on the logger.

**The logger in the tests.** It is not published (ADR-009). The invoker applications that need it
build it from its public repository at a commit pinned in `src/it`, in a pre-build script, and
install it into the local Maven repository: no credential, no workflow change, and the same
command locally and in CI. Rejected: expecting a local `mvn install` (CI would fail), and a CI step
(changes `tenavu/.github`, and a local run would differ). These applications run with
`-Pintegration` only, so not on every pull request.
