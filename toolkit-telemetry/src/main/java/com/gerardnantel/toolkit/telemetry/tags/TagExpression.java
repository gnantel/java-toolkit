package com.gerardnantel.toolkit.telemetry.tags;

import java.util.List;

/** A parsed {@code key=value} tag, not yet checked against the method it belongs to. */
record TagExpression(String key, Value value) {

    /** What the tag's value comes from. */
    sealed interface Value {
    }

    /** Text used as it is. */
    record Literal(String text) implements Value {
    }

    /** A value read from the call: a parameter, {@code this} or {@code return}, followed by the steps that lead to the value. */
    record TagPath(String root, List<Step> steps, boolean isReadAfterCall) implements Value {
        static final String INSTANCE = "this";
        static final String RETURN_VALUE = "return";
    }

    /** One step of a path: a property, or a call of a method without parameters. */
    record Step(String name, boolean isCall) {
        @Override
        public String toString() {
            return isCall ? name + "()" : name;
        }
    }
}
