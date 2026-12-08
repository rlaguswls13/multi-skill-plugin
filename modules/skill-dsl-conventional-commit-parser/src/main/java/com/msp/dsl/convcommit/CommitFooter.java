package com.msp.dsl.convcommit;

/**
 * Represents a single Conventional Commit footer entry ({@code Token: value} or {@code Token #value}).
 */
public record CommitFooter(String token, String value) {

    public boolean isBreakingChange() {
        return "BREAKING CHANGE".equals(token) || "BREAKING-CHANGE".equals(token);
    }
}
