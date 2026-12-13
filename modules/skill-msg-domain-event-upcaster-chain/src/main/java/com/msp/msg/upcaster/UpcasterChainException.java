package com.msp.msg.upcaster;

/**
 * Thrown when upcaster chain registration, validation, or version resolution fails
 * (e.g., duplicate registration, cycle detected, or schema version gap).
 */
public class UpcasterChainException extends RuntimeException {

    public UpcasterChainException(String message) {
        super(message);
    }
}
