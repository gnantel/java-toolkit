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
  the method threw, `false` otherwise.
- Without a name, the counter is named after the method: `train_model` for `trainModel`.
  Methods with the same name share that counter, even in different classes.
- Separate the parts of a name with dots and leave out `_total`: Prometheus shows
  `training.jobs` as `training_jobs_total`.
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
