// Invalid table (error-handling): a row with status 408. The deployment stops with a message that names it.
def log = new File(basedir, "build.log").text
def expected = 'tenavu-errors: tenavu/errors.yaml: row ORDERS:LATE: status must be from 400 to 599 and not 408'
assert log.contains(expected) : "the build failed, but not because of: " + expected
return true
