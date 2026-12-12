package com.msp.msg.eventstore;

/**
 * Thrown when an append operation fails optimistic concurrency validation because the
 * stream's actual version does not match the caller's expected version.
 */
public class OptimisticConcurrencyException extends RuntimeException {

    private final String streamId;
    private final long expectedVersion;
    private final long actualVersion;

    public OptimisticConcurrencyException(String streamId, long expectedVersion, long actualVersion) {
        super("Optimistic concurrency conflict on stream '" + streamId
                + "': expected version " + expectedVersion + " but actual version is " + actualVersion);
        this.streamId = streamId;
        this.expectedVersion = expectedVersion;
        this.actualVersion = actualVersion;
    }

    public String streamId() {
        return streamId;
    }

    public long expectedVersion() {
        return expectedVersion;
    }

    public long actualVersion() {
        return actualVersion;
    }
}
