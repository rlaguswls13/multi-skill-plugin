package com.msp.msg.projection;

import java.util.List;

/**
 * Batch event reader starting at {@code fromGlobalSequence} (inclusive).
 */
@FunctionalInterface
public interface EventSource {
    List<ProjectedEvent> readFrom(long fromGlobalSequence, int batchSize);
}
