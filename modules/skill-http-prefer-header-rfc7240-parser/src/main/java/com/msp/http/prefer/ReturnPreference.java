package com.msp.http.prefer;

import java.util.Locale;
import java.util.Optional;

/**
 * RFC 7240 §4.2 {@code return} preference values.
 */
public enum ReturnPreference {
    REPRESENTATION("representation"),
    MINIMAL("minimal");

    private final String token;

    ReturnPreference(String token) {
        this.token = token;
    }

    public String token() {
        return token;
    }

    public static Optional<ReturnPreference> fromValue(String raw) {
        if (raw == null) {
            return Optional.empty();
        }
        String lower = raw.trim().toLowerCase(Locale.ROOT);
        for (ReturnPreference rp : values()) {
            if (rp.token.equals(lower)) {
                return Optional.of(rp);
            }
        }
        return Optional.empty();
    }
}
