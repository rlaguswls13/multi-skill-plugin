package com.msp.sql.flyway;

/**
 * Flyway migration script type determined by filename prefix ({@code V}, {@code U}, or {@code R}).
 */
public enum MigrationType {
    VERSIONED("V"),
    REPEATABLE("R"),
    UNDO("U");

    private final String prefix;

    MigrationType(String prefix) {
        this.prefix = prefix;
    }

    public String prefix() {
        return prefix;
    }
}
