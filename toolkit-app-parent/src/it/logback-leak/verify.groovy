// Checks that the build failed on the Logback ban, not on something else.
def buildLog = new File(basedir, 'build.log').text
assert buildLog.contains('Logback is banned')
assert buildLog.contains('ch.qos.logback:logback-classic')
