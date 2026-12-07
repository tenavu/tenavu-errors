// No table: it deploys and the default table answers; and the README shows the XML this runs.
def log = new File(basedir, "build.log").text
assert log =~ /Tests:\s+1/ && log =~ /Errors:\s+0/ && log =~ /Failures:\s*0/ : "the MUnit test did not pass"
assert !new File(basedir, "src/main/resources/tenavu/errors.yaml").exists()
def squeeze = { String text -> text.replaceAll(/\s+/, " ") }
// basedir is target/it/<name>.
def readme = squeeze(new File(basedir, "../../../README.md").text)
def app = new File(basedir, "src/main/mule/app.xml").text
def blocks = [app.find(/(?s)<http:error-response.*<\/http:error-response>/),
    '<import file="tenavu/errors.xml"/>', '<configuration defaultErrorHandler-ref="tenavu-errors"/>']
blocks.each { assert squeeze(app).contains(squeeze(it)) && readme.contains(squeeze(it)) : "not in the README: " + it }
return true
