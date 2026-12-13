package com.msp.net.dmarc;

import java.util.Locale;

/**
 * DMARC requested mail receiver policy ({@code p=} and {@code sp=}, RFC 7489 §6.3).
 */
public enum DmarcPolicy {
    NONE("none"),
    QUARANTINE("quarantine"),
    REJECT("reject");

    private final String value;

    DmarcPolicy(String value) {
        this.value = value;
    }

    public String value() {
        return value;
    }

    public boolean isEnforcing() {
        return this == QUARANTINE || this == REJECT;
    }

    public static DmarcPolicy fromValue(String raw) {
        if (raw == null) {
            return null;
        }
        String lower = raw.trim().toLowerCase(Locale.ROOT);
        for (DmarcPolicy policy : values()) {
            if (policy.value.equals(lower)) {
                return policy;
            }
        }
        return null;
    }
}
