// Missing environment name (error-handling). The deployment stops with a message that names it.
def log = new File(basedir, "build.log").text
def expected = 'tenavu-errors: tenavu.environment.name is not set'
assert log.contains(expected) : "the build failed, but not because of: " + expected
assert log.contains("Failed to deploy artifact [fail-missing-environment]") : "the application deployed"
assert log.contains("app-test-suite.xml (No tests run)") && log =~ /Tests:\s+0\b/ : "a test ran, so the failure was not at deployment"
return true
