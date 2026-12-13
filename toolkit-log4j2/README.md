# toolkit-log4j2

Structured logging through the Log4j2 API. The module depends only on `log4j-api`:
the application picks the backend and its layout.

## Operation logger

`OperationLogger` logs a long-running operation's start, its progress every few
steps, and its completion or failure, as events with their own fields:

```java
OperationLogger progress = OperationLogger.builder("import-orders")
        .totalSteps(orders.size())
        .logInterval(1_000)
        .build();

try (var context = CloseableThreadContext.put("tenant", tenantId)) {
    progress.start();
    try {
        for (Order order : orders) {
            store.save(order);
            progress.reportProgress();
        }
        progress.complete();
    } catch (StoreException failure) {
        progress.fail(failure);
        throw failure;
    }
}
```

| Field       | Events                                | Value                                          |
|-------------|---------------------------------------|------------------------------------------------|
| `event`     | all                                   | `started`, `progress`, `completed` or `failed` |
| `operation` | all                                   | the name given to the builder                  |
| `total`     | all, when `totalSteps` is set         | the total number of steps                      |
| `completed` | all but `started`                     | steps reported so far                          |
| `percent`   | all but `started`, when `total` is set | whole percent of `total` completed             |
| `elapsedMs` | all but `started`                     | milliseconds since `start()`, as a number      |

- Start, progress and completion log at `INFO`. A failure logs at `ERROR` with the
  exception attached, or at the builder's `failureLevel`, such as `WARN` for an
  operation that is retried.
- Each event is a `MapMessage`, so the fields keep their types. A JSON layout such
  as Log4j's `JsonTemplateLayout` writes them as JSON; with Spring Boot's
  structured logging they appear as a JSON object in the `message` field.
- Fields that apply to a whole scope, such as a tenant or request id, go in the
  `ThreadContext` with `CloseableThreadContext`, as above.
- `enabled(false)` or `OperationLogger.noop()` gives a logger that logs nothing,
  for callers that make progress logging optional.
- Progress can be reported from several threads on one logger.
