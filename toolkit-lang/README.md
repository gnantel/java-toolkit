# toolkit-lang

Core Java helpers with no framework dependency.

## `ParameterizedFormat`

Formats `{}`-style messages exactly as the toolkit's log messages are formatted,
by delegating to Log4j's `ParameterizedMessage`:

```java
String message = ParameterizedFormat.format("Order {} has {} items", orderId, itemCount);
```

## `ExceptionUtils`

Creates and converts unchecked exceptions with `{}`-style messages:

```java
throw newIllegalArgument("Unknown currency {}", code);

try {
    return Files.readString(path);
} catch (IOException e) {
    throw asUnchecked(e, "Cannot read {}", path);
}

throw asException(OrderException.class, OrderException::new, cause, "Order {} failed", orderId);
throw newException(OrderNotFoundException::new, "Order {} not found", orderId);
```

- `unwrap` strips `InvocationTargetException` and plain `RuntimeException`
  wrappers, and stops at anything more specific. The `as...` methods unwrap
  their cause first.
- Without a message, the `as...` methods return the cause itself when it already
  has the requested type.
- Custom exception types are created through constructor references, so no
  reflection is involved.
- The last format argument may not be a `Throwable`: pass the cause to an `as...`
  method instead of appending it as a logger would.
