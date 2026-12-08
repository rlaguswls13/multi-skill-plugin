package com.msp.dsl.convcommit;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Immutable Semantic Version (major.minor.patch) value object with bump calculation.
 */
public record SemVer(int major, int minor, int patch) {

    private static final Pattern SEMVER_PATTERN = Pattern.compile("^v?(\\d+)\\.(\\d+)\\.(\\d+)$");

    public SemVer {
        if (major < 0 || minor < 0 || patch < 0) {
            throw new IllegalArgumentException("Version numbers must be non-negative");
        }
    }

    public static SemVer parse(String version) {
        if (version == null || version.isBlank()) {
            throw new IllegalArgumentException("Version string must not be null or blank");
        }
        Matcher matcher = SEMVER_PATTERN.matcher(version.trim());
        if (!matcher.matches()) {
            throw new IllegalArgumentException("Invalid SemVer string: '" + version + "'");
        }
        return new SemVer(
                Integer.parseInt(matcher.group(1)),
                Integer.parseInt(matcher.group(2)),
                Integer.parseInt(matcher.group(3))
        );
    }

    public SemVer bump(SemVerBump bump) {
        if (bump == null) {
            return this;
        }
        return switch (bump) {
            case MAJOR -> new SemVer(major + 1, 0, 0);
            case MINOR -> new SemVer(major, minor + 1, 0);
            case PATCH -> new SemVer(major, minor, patch + 1);
            case NONE -> this;
        };
    }

    @Override
    public String toString() {
        return major + "." + minor + "." + patch;
    }
}
