package com.msp.test.chaosmonkey;

/**
 * Default unchecked exception thrown by {@link ChaosMonkey} when a fault is injected.
 */
public class ChaosException extends RuntimeException {

    private final long invocationNumber;

    public ChaosException(String message) {
        this(message, -1L);
    }

    public ChaosException(String message, long invocationNumber) {
        super(message);
        this.invocationNumber = invocationNumber;
    }

    /**
     * Returns the 1-based invocation number on which this chaos fault occurred, or {@code -1} if unspecified.
     */
    public long getInvocationNumber() {
        return invocationNumber;
    }
}
