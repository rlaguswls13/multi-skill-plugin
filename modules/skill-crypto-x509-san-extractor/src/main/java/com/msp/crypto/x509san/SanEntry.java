package com.msp.crypto.x509san;

import java.util.Objects;

/**
 * Single extracted Subject Alternative Name (or CN fallback) entry.
 */
public record SanEntry(SanType type, String value) {

    public SanEntry {
        Objects.requireNonNull(type, "type must not be null");
        Objects.requireNonNull(value, "value must not be null");
    }
}
