package com.gerardnantel.toolkit.telemetry.tags;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.StringWriter;
import java.lang.reflect.Method;
import java.util.List;
import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.Appender;
import org.apache.logging.log4j.core.Logger;
import org.apache.logging.log4j.core.appender.WriterAppender;
import org.apache.logging.log4j.core.layout.PatternLayout;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Tests that a tag that can't be read during a call is logged and has no value, and never throws. */
class FailedReadTest {
    private final List<Logger> loggers = List.of(loggerOf(TagReader.class), loggerOf(RuntimeStepReader.class));
    private final StringWriter log = new StringWriter();
    private final Appender captured = WriterAppender.newBuilder()
            .setName("captured")
            .setTarget(log)
            .setLayout(PatternLayout.newBuilder().withPattern("%level %throwable{short.message}%n").build())
            .build();

    private static Logger loggerOf(Class<?> type) {
        return (Logger) LogManager.getLogger(type);
    }

    @BeforeEach
    void captureEvents() {
        captured.start();
        loggers.forEach(this::captureEventsOf);
    }

    private void captureEventsOf(Logger logger) {
        logger.setAdditive(false);
        logger.setLevel(Level.ALL);
        logger.addAppender(captured);
    }

    @AfterEach
    void releaseEvents() {
        loggers.forEach(logger -> logger.removeAppender(captured));
    }

    @Test
    void warnsOnceAboutAMethodThatThrows() throws NoSuchMethodException {
        TagReader reader = prepare("x={this.fail()}");

        assertThat(reader.read(new FailingBean(), new Object[] {"value"}, null)).isEmpty();
        assertThat(reader.read(new FailingBean(), new Object[] {"value"}, null)).isEmpty();

        assertThat(log.toString().lines()).containsExactly("WARN broken", "DEBUG broken");
    }

    @Test
    void hasNoValueWhenTheTextOfTheValueFails() throws NoSuchMethodException {
        assertThat(prepare("x={this}").read(new FailingBean(), new Object[] {"value"}, null)).isEmpty();
    }

    @Test
    void warnsOncePerClassAboutAStepTheValueDoesNotHave() throws NoSuchMethodException {
        TagReader reader = prepare("x={value.unknown}");

        assertThat(reader.read(new FailingBean(), new Object[] {"text"}, null)).isEmpty();
        assertThat(reader.read(new FailingBean(), new Object[] {"text"}, null)).isEmpty();
        assertThat(reader.read(new FailingBean(), new Object[] {1}, null)).isEmpty();

        assertThat(log.toString().lines().map(String::strip)).containsExactly("WARN", "WARN");
    }

    private static TagReader prepare(String tag) throws NoSuchMethodException {
        Method method = FailingBean.class.getDeclaredMethod("accept", Object.class);
        return TagReaderFactory.prepare(TaggedMethod.withOwnTags(method, FailingBean.class), List.of(tag)).getFirst();
    }

    /** A bean whose tag method and text both fail. */
    @SuppressWarnings("unused")
    private static final class FailingBean {
        void accept(Object value) {
        }

        private String fail() {
            throw new IllegalStateException("broken");
        }

        @Override
        public String toString() {
            return fail();
        }
    }
}
