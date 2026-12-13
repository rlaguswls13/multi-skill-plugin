package com.msp.net.dmarc;

import java.util.Locale;

/**
 * DMARC identifier alignment mode ({@code adkim=} and {@code aspf=}, RFC 7489 §6.3).
 */
public enum DmarcAlignmentMode {
    RELAXED("r"),
    STRICT("s");

    private final String code;

    DmarcAlignmentMode(String code) {
        this.code = code;
    }

    public String code() {
        return code;
    }

    public static DmarcAlignmentMode fromCode(String raw) {
        if (raw == null) {
            return null;
        }
        return switch (raw.trim().toLowerCase(Locale.ROOT)) {
            case "r" -> RELAXED;
            case "s" -> STRICT;
            default -> null;
        };
    }
}
