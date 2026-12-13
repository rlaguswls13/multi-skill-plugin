package com.msp.msg.dlq;

import java.util.List;

/**
 * Summary report produced by a {@link DeadLetterReprocessor#replay} run.
 */
public record ReplayReport(
        int examined,
        int matched,
        int replayedSucceeded,
        int replayedFailed,
        int skippedNotDue,
        int skippedMaxRetries,
        List<String> succeededIds,
        List<String> failedIds,
        List<String> exhaustedIds
) {
    public ReplayReport {
        succeededIds = List.copyOf(succeededIds);
        failedIds = List.copyOf(failedIds);
        exhaustedIds = List.copyOf(exhaustedIds);
    }
}
