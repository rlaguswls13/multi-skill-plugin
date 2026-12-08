package com.msp.http.prefer;

import java.util.Locale;
import java.util.Optional;

/**
 * RFC 7240 §4.4 {@code handling} preference values.
 */
public enum HandlingPreference {
    STRICT("strict"),
    LENIENT("lenient");

    private final String token;

    HandlingPreference(String token) {
        this.token = token;
    }

    public String token() {
        return token;
    }

    public static Optional<HandlingPreference> fromValue(String raw) {
        if (raw == null) {
            return Optional.empty();
        }
        String lower = raw.trim().toLowerCase(Locale.ROOT);
        for (HandlingPreference hp : values()) {
            if (hp.token.equals(lower)) {
                return Optional.of(hp);
            }
        }
        return Optional.empty();
    }
}
