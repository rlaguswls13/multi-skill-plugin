package com.msp.http.webhookreplay;

/**
 * Outcome classification for webhook replay window and nonce/delivery-ID verification.
 */
public enum ReplayCheckStatus {
    /** Timestamp is within tolerance and delivery ID has not been seen within TTL. */
    ACCEPTED,
    /** Delivery ID was already recorded and has not expired. */
    REJECTED_REPLAY_DUPLICATE,
    /** Timestamp is older than {@code now - tolerance}. */
    REJECTED_TIMESTAMP_TOO_OLD,
    /** Timestamp is further in the future than {@code now + tolerance}. */
    REJECTED_TIMESTAMP_IN_FUTURE,
    /** Delivery ID or timestamp was null/blank/invalid. */
    REJECTED_INVALID_INPUT
}
