package com.gerardnantel.toolkit.telemetry.interception;

import java.util.List;

/**
 * A call that has ended, with the value of each of its tags.
 *
 * @param hasFailed
 *            whether the method threw
 */
public record CompletedCall(List<CallTag> tags, boolean hasFailed) {
}
