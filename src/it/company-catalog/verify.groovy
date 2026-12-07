// Company catalog from a jar: its rows decide responses, under the application's own.
def log = new File(basedir, "build.log").text
assert log =~ /Tests:\s+2/ && log =~ /Errors:\s+0/ && log =~ /Failures:\s*0/ : "the two MUnit tests did not both pass"
return true
