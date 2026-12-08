package com.msp.val.semverrange;

import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Immutable Semantic Versioning 2.0.0 value object with strict parsing and standard precedence comparison.
 */
public record SemVer(
        int major,
        int minor,
        int patch,
        String prerelease,
        String buildMetadata
) implements Comparable<SemVer> {

    private static final Pattern SEMVER_PATTERN = Pattern.compile(
            "^v?(0|[1-9]\\d*)\\.(0|[1-9]\\d*)\\.(0|[1-9]\\d*)"
                    + "(?:-((?:0|[1-9]\\d*|\\d*[a-zA-Z-][0-9a-zA-Z-]*)(?:\\.(?:0|[1-9]\\d*|\\d*[a-zA-Z-][0-9a-zA-Z-]*))*))?"
                    + "(?:\\+([0-9a-zA-Z-]+(?:\\.[0-9a-zA-Z-]+)*))?$");

    public SemVer {
        if (major < 0 || minor < 0 || patch < 0) {
            throw new IllegalArgumentException("Version numbers must be non-negative");
        }
        prerelease = (prerelease == null || prerelease.isEmpty()) ? null : prerelease;
        buildMetadata = (buildMetadata == null || buildMetadata.isEmpty()) ? null : buildMetadata;
    }

    public static SemVer of(int major, int minor, int patch) {
        return new SemVer(major, minor, patch, null, null);
    }

    public static SemVer parse(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("SemVer string must not be null or blank");
        }
        Matcher m = SEMVER_PATTERN.matcher(raw.trim());
        if (!m.matches()) {
            throw new IllegalArgumentException("Invalid SemVer string: '" + raw + "'");
        }
        return new SemVer(
                Integer.parseInt(m.group(1)),
                Integer.parseInt(m.group(2)),
                Integer.parseInt(m.group(3)),
                m.group(4),
                m.group(5));
    }

    public boolean hasPrerelease() {
        return prerelease != null;
    }

    public boolean sameCoreTuple(SemVer other) {
        return this.major == other.major && this.minor == other.minor && this.patch == other.patch;
    }

    @Override
    public int compareTo(SemVer other) {
        Objects.requireNonNull(other, "other must not be null");
        int cmp = Integer.compare(this.major, other.major);
        if (cmp != 0) return cmp;
        cmp = Integer.compare(this.minor, other.minor);
        if (cmp != 0) return cmp;
        cmp = Integer.compare(this.patch, other.patch);
        if (cmp != 0) return cmp;

        if (this.prerelease == null && other.prerelease == null) return 0;
        if (this.prerelease == null) return 1;
        if (other.prerelease == null) return -1;

        String[] leftIds = this.prerelease.split("\\.");
        String[] rightIds = other.prerelease.split("\\.");
        int len = Math.min(leftIds.length, rightIds.length);
        for (int i = 0; i < len; i++) {
            int idCmp = comparePrereleaseId(leftIds[i], rightIds[i]);
            if (idCmp != 0) return idCmp;
        }
        return Integer.compare(leftIds.length, rightIds.length);
    }

    private static int comparePrereleaseId(String left, String right) {
        boolean leftNum = isNumeric(left);
        boolean rightNum = isNumeric(right);
        if (leftNum && rightNum) {
            return Long.compare(Long.parseLong(left), Long.parseLong(right));
        }
        if (leftNum) return -1;
        if (rightNum) return 1;
        return left.compareTo(right);
    }

    private static boolean isNumeric(String s) {
        if (s.isEmpty()) return false;
        for (int i = 0; i < s.length(); i++) {
            if (!Character.isDigit(s.charAt(i))) return false;
        }
        return true;
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        sb.append(major).append('.').append(minor).append('.').append(patch);
        if (prerelease != null) {
            sb.append('-').append(prerelease);
        }
        if (buildMetadata != null) {
            sb.append('+').append(buildMetadata);
        }
        return sb.toString();
    }
}
