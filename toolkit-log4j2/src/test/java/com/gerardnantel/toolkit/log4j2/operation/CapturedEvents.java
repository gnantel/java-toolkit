package com.gerardnantel.toolkit.log4j2.operation;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.appender.AbstractAppender;
import org.apache.logging.log4j.core.config.Property;

/** Captures, in memory, every event that Log4j Core routes to one logger at any level. */
final class CapturedEvents extends AbstractAppender {
    private final List<LogEvent> events = new CopyOnWriteArrayList<>();
    private final org.apache.logging.log4j.core.Logger logger;

    private CapturedEvents(String loggerName) {
        super(loggerName, null, null, true, Property.EMPTY_ARRAY);
        logger = (org.apache.logging.log4j.core.Logger) LogManager.getLogger(loggerName);
    }

    static CapturedEvents of(String loggerName) {
        CapturedEvents captured = new CapturedEvents(loggerName);
        captured.start();
        captured.logger.setAdditive(false);
        captured.logger.setLevel(Level.ALL);
        captured.logger.addAppender(captured);
        return captured;
    }

    Logger logger() {
        return logger;
    }

    @Override
    public void append(LogEvent event) {
        events.add(event.toImmutable());
    }

    List<LogEvent> events() {
        return List.copyOf(events);
    }

    void detach() {
        logger.removeAppender(this);
        stop();
    }
}
