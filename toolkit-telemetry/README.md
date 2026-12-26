# toolkit-telemetry

Telemetry for Spring beans, with tags whose values come from the call itself.

## `@Counted`

Counts the calls of a bean's method in a Micrometer counter:

```java
@Counted(value = "training.jobs", tags = {"status={return.status}", "region=eu"})
public TrainingResult train(String jobId, TrainingConfig config) { ... }
```

In a Spring Boot application with a `MeterRegistry`, such as one with Actuator, adding the
dependency is enough. Without a registry the annotation does nothing.

- Each call that returns or throws counts once. The tag `error` is always there: `true` when
  the method threw, `false` otherwise. [Asynchronous methods](#asynchronous-methods) count when
  their work completes.
- Without a name, the counter is named after the method: `train_model` for `trainModel`.
  Methods with the same name share that counter, even in different classes, unless the classes
  have a [namespace](#metricnamespace). Renaming the method renames the counter, unless you give
  the old name explicitly.
- Separate the parts of a name with dots and leave out `_total`: Prometheus shows
  `training.jobs` as `training_jobs_total`.
- Each part of a name starts with an ASCII letter and contains only ASCII letters, digits and
  underscores. Anything else stops the application from starting, because Prometheus would
  replace it, which can make two names the same. If a method's name doesn't fit, give an
  explicit name.
- A tag without a value is recorded as `none`, because Prometheus needs the same tag keys on
  every series of a metric. For the same reason, methods that share a counter should have the
  same tag keys. Otherwise, give each its own name.
- **Don't use tags with many different values, such as IDs.** Every distinct value creates
  another time series, which costs memory in the application and in the metrics backend.
- Put it on the method of the bean's class, not on that of an interface. Only calls through the
  Spring proxy count, so a bean calling its own method doesn't.
- A mistake in the annotation stops the application from starting. So does annotating a private,
  static or final method, which a proxy can't intercept.
- A call that can't be recorded is logged and carries on.
- It can't be combined with [`@Timed`](#timed) on the same method, which stops the application
  from starting. `@Timed` already counts the calls and the failures, so keep that one.

## `@Timed`

Records how long each call of a bean's method takes, in a Micrometer timer:

```java
@Timed(value = "training.duration", tags = {"status={return.status}", "region=eu"})
public TrainingResult train(String jobId, TrainingConfig config) { ... }
```

Its tags, including `error`, its names and its limits are those of [`@Counted`](#counted), except
for the following:

- It already counts calls and failures, so it **can't be combined with `@Counted`** on the same
  method: that stops the application from starting. A class can use each on different methods.
- Prometheus shows `training.duration` as `training_duration_seconds_count` (the number of
  calls), `_sum` (the total time) and `_max` (the longest recent call). Leave the unit out of the
  name. With the tag `error="true"`, `_count` is the number of failures.
- Without a name, the timer is named after the method, with a suffix: `train_model_duration` for
  `trainModel`. Micrometer rejects a timer and a counter with the same name, so keep explicit
  names apart too.
- The time of an [asynchronous method](#asynchronous-methods) lasts until its work completes.
- Reading the tags is not part of the time, but a transaction around the method is.
- Histograms and percentiles are configured with Spring Boot's
  `management.metrics.distribution` properties.

## Asynchronous methods

When a method returns a `CompletionStage`, such as a `CompletableFuture`, `@Counted` and `@Timed`
record the call, and [`@Traced`](#traced) ends its span, when the stage completes rather than when
the method returns:

```java
@Timed(value = "training.duration", tags = "status={return.status}")
public CompletableFuture<TrainingResult> train(String jobId) { ... }
```

- `{return}` is the value that the stage completes with, and `{return.status}` is checked against
  the stage's type argument, here `TrainingResult`. Tags with `+` are read on completion too.
- A stage that fails or is cancelled counts as an error. A stage that never completes is not
  recorded, and its span never ends.
- If the method itself throws or returns `null`, the call is recorded at once.
- The declared return type decides, so a stage returned as an `Object` or a `Future` is recorded
  when the method returns.
- The caller gets the very stage that the method returned, so cancelling it works as usual.
- A `CompletableFuture` runs the callbacks that the caller adds before it runs the recording. The
  time and the span therefore include callbacks that run on the completing thread. If they are
  slow, add them with an `Async` method, such as `thenApplyAsync`.

## `@MetricNamespace`

Prefixes the names of all the metrics that a class's methods record:

```java
@MetricNamespace("training")
public class TrainingService {
    @Counted
    public Model trainModel(String jobId) { ... }   // training.train_model

    @Counted("cancellations")
    public void cancel(String jobId) { ... }        // training.cancellations
}
```

It is optional, but **recommended for every class that relies on default names**. Without it,
methods of the same name in unrelated classes silently record into the same metric.

- The namespace applies to default and explicit names alike, so don't repeat it in the name.
- Subclasses inherit it and can set their own. The namespace is that of the bean's class, also
  for a method inherited from a superclass.
- It has no effect on an interface.
- It can have several parts, such as `app.training`, in the same format as a metric's name.
- A blank or invalid namespace on a class with metrics stops the application from starting.
- The class's name is never used as a namespace. A method's name usually makes a good metric
  name, but a class's name, such as `TrainingServiceImpl`, often makes a poor namespace.

## `@Traced`

Runs each call of a bean's method in a span of its own, created with Micrometer Tracing:

```java
@Traced(tags = {"job={jobId}", "model={return.modelId}"})
public TrainingResult train(String jobId, TrainingConfig config) { ... }
```

It needs a Micrometer Tracing `Tracer`, such as the one that Spring Boot configures with
`spring-boot-starter-opentelemetry`. Without one, or without Micrometer Tracing on the classpath,
the annotation does nothing.

- The span is a child of the current span, and is itself current during the call, so spans
  created by the method become its children.
- Without a name, the span is named after the class that declares the method and the method:
  `Trainer.train`.
- Tags become attributes of the span. Values such as IDs are fine here, unlike in metrics. A tag
  without a value is left off the span.
- An exception that the method throws is recorded on the span and marks it as an error.
- The span of an [asynchronous method](#asynchronous-methods) ends when its work completes, and the
  exception that the work fails with is recorded on it. The span is only current on the calling
  thread, until the method returns. Making it current on other threads is left to Micrometer's
  context propagation.
- With `@Counted` or `@Timed` on the same method, the call is recorded while its span is current,
  unless it is asynchronous and its work completes after the method has returned.
- Like `@Counted`, it belongs on the method of the bean's class, only sees calls through the Spring
  proxy, and stops the application from starting when the annotation has a mistake or a proxy can't
  intercept the method. A span that can't be created or recorded is logged, and the call carries on.

## Tag syntax

A tag is `key=value`, split at the first `=`. A value without braces is used as it is.
A value in braces is a path that is read from the call:

| Tag | Value |
|---|---|
| `region=eu` | The text `eu` |
| `job={jobId}` | A parameter, by name |
| `retries={config.maxRetries}` | A property of a parameter |
| `status={this.status}` | An instance field, private ones included |
| `items={items.size()}` | The result of a method without parameters |
| `size={this.sizeBucket()}` | A value computed by the class, whose method can be private |
| `model={return.modelId}` | A property of the return value, read after the call |
| `count={+this.count}` | A value read after the call instead of before it |

- A property is a record component, a getter, a field or a map key, in that order; on a
  `Map` it is always a key. It never calls a method just because it has the same name.
- There are no arguments, indexes or operators. For anything a path can't express, write a
  method and call it. Such a method runs on every call, so it should be quick and have no side
  effects.
- A path has no value when anything along it is `null`.

## Mistakes and failures

Tags are checked when they are prepared, and a mistake such as an unknown parameter is an
`IllegalArgumentException` that names the method and the tag. Keep in mind:

- Parameter names are only available in classes compiled with `-parameters`, which Spring
  Boot's parent POM turns on.
- Checks use declared types, type arguments included: an element of a `List<Job>` or of a
  `List<? extends Job>` is checked as a `Job`, so a member that only a subclass has is a mistake.
- A type that isn't known, such as `Object` or an element of a raw list, can't be checked. The next step
  of the path is looked up during the call instead, once per class of value.

A value that can't be read during a call is logged and left out. It never makes the call fail.
