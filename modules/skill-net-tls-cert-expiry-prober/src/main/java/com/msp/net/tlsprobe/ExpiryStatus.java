package com.msp.net.tlsprobe;

/**
 * Validity and expiry status of an X.509 certificate relative to a reference timestamp.
 */
public enum ExpiryStatus {
    VALID,
    EXPIRING_SOON,
    EXPIRED,
    NOT_YET_VALID
}
