package com.gerardnantel.toolkit.log4j2.operation;

import org.apache.logging.log4j.message.MapMessage;

/**
 * One operation event's fields. Numeric fields keep their type, so a JSON layout writes them as numbers.
 */
final class OperationEvent extends MapMessage<OperationEvent, Object> {
    OperationEvent(String eventName, String operation) {
        with("event", eventName);
        with("operation", operation);
    }
}
