package com.gerardnantel.toolkit.telemetry.metrics;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import io.micrometer.core.instrument.MeterRegistry;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.TransactionSystemException;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.AbstractPlatformTransactionManager;
import org.springframework.transaction.support.DefaultTransactionStatus;

/** Tests that a call is counted after its transaction has ended. */
class CountedTransactionTest {

    @Test
    void countsAFailedCommitAsAnError() {
        CountedContext.withRegistry()
                .withUserConfiguration(Transactions.class)
                .withBean(FailingCommits.class)
                .withBean(Orders.class)
                .run(context -> {
                    Throwable thrown = catchThrowable(() -> context.getBean(Orders.class).save());

                    assertThat(thrown).isSameAs(context.getBean(FailingCommits.class).failure);
                    assertThat(RecordedCounts.ofJobs(context.getBean(MeterRegistry.class)))
                            .containsOnly(Map.entry("jobs{error=true}", 1));
                });
    }

    /** Turns on {@link Transactional}. */
    @Configuration(proxyBeanMethods = false)
    @EnableTransactionManagement
    static class Transactions {
    }

    /** A transaction manager whose transactions can't be committed. */
    static class FailingCommits extends AbstractPlatformTransactionManager {
        private final TransactionSystemException failure = new TransactionSystemException("commit failed");

        @Override
        protected Object doGetTransaction() {
            return new Object();
        }

        @Override
        protected void doBegin(Object transaction, TransactionDefinition definition) {
        }

        @Override
        protected void doCommit(DefaultTransactionStatus status) {
            throw failure;
        }

        @Override
        protected void doRollback(DefaultTransactionStatus status) {
        }
    }

    /** A bean whose method succeeds, but whose transaction doesn't. */
    static class Orders {
        @Transactional
        @Counted("jobs")
        public void save() {
        }
    }
}
