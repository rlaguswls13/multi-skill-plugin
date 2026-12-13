package com.msp.sql.flyway;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Numeric/semantic Flyway migration version supporting dot- or underscore-separated
 * arbitrarily large segments (e.g. {@code 1.2.10}, {@code 1_2_10}, {@code 202604081230.1}).
 */
public final class MigrationVersion implements Comparable<MigrationVersion> {

    private static final Pattern VALID_VERSION = Pattern.compile("^[0-9]+([._][0-9]+)*$");

    private final String rawVersion;
    private final List<BigInteger> segments;

    private MigrationVersion(String rawVersion, List<BigInteger> segments) {
        this.rawVersion = rawVersion;
        this.segments = List.copyOf(segments);
    }

    public static MigrationVersion parse(String rawVersion) {
        if (rawVersion == null || !VALID_VERSION.matcher(rawVersion).matches()) {
            throw new IllegalArgumentException("Invalid Flyway migration version: " + rawVersion);
        }
        String[] parts = rawVersion.split("[._]");
        List<BigInteger> parsed = new ArrayList<>(parts.length);
        for (String part : parts) {
            parsed.add(new BigInteger(part));
        }
        return new MigrationVersion(rawVersion, parsed);
    }

    public String rawVersion() {
        return rawVersion;
    }

    public List<BigInteger> segments() {
        return segments;
    }

    public String normalized() {
        return segments.stream()
                .map(BigInteger::toString)
                .collect(Collectors.joining("."));
    }

    @Override
    public int compareTo(MigrationVersion other) {
        Objects.requireNonNull(other, "other must not be null");
        int maxLen = Math.max(this.segments.size(), other.segments.size());
        for (int i = 0; i < maxLen; i++) {
            BigInteger a = i < this.segments.size() ? this.segments.get(i) : BigInteger.ZERO;
            BigInteger b = i < other.segments.size() ? other.segments.get(i) : BigInteger.ZERO;
            int cmp = a.compareTo(b);
            if (cmp != 0) {
                return cmp;
            }
        }
        return 0;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof MigrationVersion that)) {
            return false;
        }
        return this.compareTo(that) == 0;
    }

    @Override
    public int hashCode() {
        int end = segments.size();
        while (end > 1 && segments.get(end - 1).equals(BigInteger.ZERO)) {
            end--;
        }
        return segments.subList(0, end).hashCode();
    }

    @Override
    public String toString() {
        return normalized();
    }
}
