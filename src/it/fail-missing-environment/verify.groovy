// Missing environment name (error-handling). The deployment stops with a message that names it.
def log = new File(basedir, "build.log").text
def expected = 'tenavu-errors: tenavu.environment.name is not set'
assert log.contains(expected) : "the build failed, but not because of: " + expected
return true
