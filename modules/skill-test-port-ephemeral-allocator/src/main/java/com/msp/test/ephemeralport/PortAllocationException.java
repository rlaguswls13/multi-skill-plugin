package com.msp.test.ephemeralport;

/**
 * Unchecked exception thrown when an ephemeral port cannot be allocated from the operating system.
 */
public class PortAllocationException extends RuntimeException {

    public PortAllocationException(String message) {
        super(message);
    }

    public PortAllocationException(String message, Throwable cause) {
        super(message, cause);
    }
}
