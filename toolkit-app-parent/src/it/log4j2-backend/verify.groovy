// Checks that each application's dependency tree has Log4j Core and no Logback.
for (application in ['web-app', 'starter-app']) {
    def tree = new File(basedir, "${application}/dependency-tree.txt").text
    assert tree.contains('org.apache.logging.log4j:log4j-core:')
    assert !tree.contains('ch.qos.logback:')
}
