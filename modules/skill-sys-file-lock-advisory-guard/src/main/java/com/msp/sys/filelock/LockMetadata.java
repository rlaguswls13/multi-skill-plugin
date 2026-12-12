package com.msp.sys.filelock;

import java.time.Instant;
import java.util.Objects;

/**
 * Metadata recorded inside an advisory lock file for observability and stale-lock diagnostics.
 */
public record LockMetadata(long pid, Instant acquiredAt, String owner) {

    public LockMetadata {
        Objects.requireNonNull(acquiredAt, "acquiredAt must not be null");
        owner = owner == null ? "" : owner;
    }

    public String serialize() {
        return "pid=" + pid + "\n"
                + "acquiredAt=" + acquiredAt.toString() + "\n"
                + "owner=" + owner.replace('\n', ' ').replace('\r', ' ') + "\n";
    }

    public static LockMetadata parse(String content) {
        if (content == null || content.isBlank()) {
            return null;
        }
        long pid = -1L;
        Instant acquiredAt = null;
        String owner = "";
        for (String line : content.split("\\R")) {
            int eq = line.indexOf('=');
            if (eq <= 0) {
                continue;
            }
            String key = line.substring(0, eq).trim();
            String val = line.substring(eq + 1).trim();
            switch (key) {
                case "pid" -> {
                    try {
                        pid = Long.parseLong(val);
                    } catch (NumberFormatException ignored) {
                        pid = -1L;
                    }
                }
                case "acquiredAt" -> {
                    try {
                        acquiredAt = Instant.parse(val);
                    } catch (Exception ignored) {
                        acquiredAt = null;
                    }
                }
                case "owner" -> owner = val;
                default -> {
                    // ignore unknown fields
                }
            }
        }
        if (acquiredAt == null) {
            return null;
        }
        return new LockMetadata(pid, acquiredAt, owner);
    }
}
