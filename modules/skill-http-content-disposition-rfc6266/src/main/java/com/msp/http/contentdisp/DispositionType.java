package com.msp.http.contentdisp;

import java.util.Locale;

/**
 * RFC 6266 / RFC 7578 HTTP {@code Content-Disposition} disposition types.
 */
public enum DispositionType {
    INLINE("inline"),
    ATTACHMENT("attachment"),
    FORM_DATA("form-data");

    private final String token;

    DispositionType(String token) {
        this.token = token;
    }

    public String token() {
        return token;
    }

    public static DispositionType fromToken(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("Disposition type must not be blank");
        }
        String lower = raw.trim().toLowerCase(Locale.ROOT);
        for (DispositionType dt : values()) {
            if (dt.token.equals(lower)) {
                return dt;
            }
        }
        throw new IllegalArgumentException("Unsupported Content-Disposition type: '" + raw + "'");
    }
}
