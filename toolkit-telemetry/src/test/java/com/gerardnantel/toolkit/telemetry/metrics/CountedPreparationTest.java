package com.gerardnantel.toolkit.telemetry.metrics;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;

import com.gerardnantel.toolkit.telemetry.tags.TagReaderFactory;
import io.micrometer.core.instrument.MeterRegistry;
import java.util.Map;
import java.util.function.UnaryOperator;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.springframework.beans.factory.config.BeanDefinition;

/** Tests that tags are parsed and looked up once, when the bean is created, and not again by calls or by other beans of the class. */
class CountedPreparationTest {

    @Test
    void preparesTheTagsOfAMethodOnce() {
        try (MockedStatic<TagReaderFactory> tagReaderFactory = mockStatic(TagReaderFactory.class, CALLS_REAL_METHODS)) {
            MetricsContextFactory.withRegistry()
                    .withBean(Greeter.class, Greeter::new, definition -> definition.setScope(BeanDefinition.SCOPE_PROTOTYPE))
                    .run(context -> {
                        Greeter greeter = context.getBean(Greeter.class);
                        tagReaderFactory.verify(() -> TagReaderFactory.prepare(any(), any()), times(1));

                        greeter.apply("ada");
                        greeter.apply("ada");
                        context.getBean(Greeter.class).apply("ada");

                        tagReaderFactory.verify(() -> TagReaderFactory.prepare(any(), any()), times(1));
                        assertThat(RecordedCountReader.ofJobs(context.getBean(MeterRegistry.class)))
                                .containsOnly(Map.entry("jobs{error=false, name=ada}", 3));
                    });
        }
    }

    /** A bean with one counted method, which its generic interface declares too. */
    static class Greeter implements UnaryOperator<String> {
        @Override
        @Counted(value = "jobs", tags = "name={name}")
        public String apply(String name) {
            return "Hello " + name;
        }
    }
}
