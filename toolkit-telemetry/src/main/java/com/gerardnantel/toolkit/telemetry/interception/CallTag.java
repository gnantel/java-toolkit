package com.gerardnantel.toolkit.telemetry.interception;

import com.gerardnantel.toolkit.telemetry.tags.TagReader;
import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

/**
 * A tag of one call.
 *
 * @param value
 *            the value as text, or empty if the call had none or it couldn't be read
 */
public record CallTag(String key, Optional<String> value) {

    static List<CallTag> readAll(List<TagReader> readers, Object target, @Nullable Object[] arguments, @Nullable Object returnValue) {
        return readers.stream().map(reader -> new CallTag(reader.key(), reader.read(target, arguments, returnValue))).toList();
    }
}
