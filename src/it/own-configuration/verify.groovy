// Next to the application's own configuration: it deploys.
def log = new File(basedir, "build.log").text
assert log =~ /Tests:\s+1/ && log =~ /Errors:\s+0/ && log =~ /Failures:\s*0/ : "the MUnit test did not pass"
return true
