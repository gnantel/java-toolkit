package com.gerardnantel.toolkit.log4j2.operation;

/** An {@link OperationLogger} that logs nothing. */
enum NoopOperationLogger implements OperationLogger {
    INSTANCE;

    @Override
    public void start() {
    }

    @Override
    public void reportProgress() {
    }

    @Override
    public void complete() {
    }

    @Override
    public void fail(Throwable failure) {
    }
}
