package com.msp.fmt.jsondeepmerge;

/**
 * Policy controlling how an explicit {@code null} value in the override object is handled.
 */
public enum NullHandling {
    /** Overwrite the target key with {@code null} (retaining the key). */
    OVERWRITE,
    /** Ignore {@code null} entries in the override object (keep base value if present). */
    IGNORE_NULL,
    /** Delete the key from the merged object (RFC 7396 semantics). */
    DELETE_KEY
}
