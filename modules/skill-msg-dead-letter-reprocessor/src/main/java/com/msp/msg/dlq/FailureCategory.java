package com.msp.msg.dlq;

/**
 * Standardized failure categories for dead-lettered messages.
 */
public enum FailureCategory {
    TRANSIENT_NETWORK,
    TIMEOUT,
    DESERIALIZATION_ERROR,
    VALIDATION_ERROR,
    DOWNSTREAM_UNAVAILABLE,
    POISON_PILL,
    UNKNOWN
}
