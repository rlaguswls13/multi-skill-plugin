package com.msp.cloud.versionskew;

import java.util.Objects;

/**
 * Evaluates client-server SemVer compatibility to detect version skew,
 * deprecation warnings, and mandatory force-update boundaries.
 */
public final class VersionSkewDetector {

    public enum CompatibilityStatus { COMPATIBLE, DEPRECATION_WARNING, FORCE_UPDATE_REQUIRED }

    public record SemVer(int major, int minor, int patch) implements Comparable<SemVer> {
        public static SemVer parse(String raw) {
            Objects.requireNonNull(raw, "version must not be null");
            String clean = raw.trim();
            if (clean.startsWith("v") || clean.startsWith("V")) {
                clean = clean.substring(1);
            }
            int dash = clean.indexOf('-');
            if (dash >= 0) {
                clean = clean.substring(0, dash);
            }
            String[] parts = clean.split("\\.");
            if (parts.length != 3) {
                throw new IllegalArgumentException("Invalid SemVer: " + raw);
            }
            return new SemVer(Integer.parseInt(parts[0]), Integer.parseInt(parts[1]), Integer.parseInt(parts[2]));
        }

        @Override
        public int compareTo(SemVer o) {
            int c = Integer.compare(major, o.major);
            if (c != 0) return c;
            c = Integer.compare(minor, o.minor);
            if (c != 0) return c;
            return Integer.compare(patch, o.patch);
        }
    }

    public record SkewDecision(CompatibilityStatus status, SemVer clientVersion, SemVer minSupported, SemVer recommended) {}

    private final SemVer minSupported;
    private final SemVer recommended;

    public VersionSkewDetector(String minSupportedVersion, String recommendedVersion) {
        this.minSupported = SemVer.parse(minSupportedVersion);
        this.recommended = SemVer.parse(recommendedVersion);
        if (this.recommended.compareTo(this.minSupported) < 0) {
            throw new IllegalArgumentException("recommendedVersion must be >= minSupportedVersion");
        }
    }

    public SkewDecision evaluate(String clientVersionStr) {
        SemVer client = SemVer.parse(clientVersionStr);
        if (client.compareTo(minSupported) < 0) {
            return new SkewDecision(CompatibilityStatus.FORCE_UPDATE_REQUIRED, client, minSupported, recommended);
        }
        if (client.compareTo(recommended) < 0) {
            return new SkewDecision(CompatibilityStatus.DEPRECATION_WARNING, client, minSupported, recommended);
        }
        return new SkewDecision(CompatibilityStatus.COMPATIBLE, client, minSupported, recommended);
    }
}
