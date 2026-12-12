package com.msp.test.seededfaker;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.UUID;

/**
 * Deterministic seeded global test data factory producing reproducible RFC 4122 v4 UUIDs,
 * emails, usernames, IPv4 addresses, dates/instants, and weighted enum/value choices.
 */
public final class SeededFaker {

    private static final String[] FIRST_NAMES = {
            "alex", "morgan", "taylor", "jordan", "casey", "riley", "avery", "quinn",
            "devon", "harper", "logan", "blake", "jamie", "drew", "cameron", "skyler"
    };

    private static final String[] LAST_NAMES = {
            "smith", "johnson", "kim", "lee", "park", "chen", "garcia", "miller",
            "davis", "wilson", "moore", "anderson", "thomas", "jackson", "white", "harris"
    };

    private static final String[] EMAIL_DOMAINS = {
            "example.com", "test.dev", "acme.io", "mail.org", "sample.net"
    };

    private static final LocalDate DEFAULT_START_DATE = LocalDate.of(2000, 1, 1);
    private static final LocalDate DEFAULT_END_DATE = LocalDate.of(2030, 12, 31);

    private final long seed;
    private final Random random;

    public SeededFaker(long seed) {
        this.seed = seed;
        this.random = new Random(seed);
    }

    public static SeededFaker withSeed(long seed) {
        return new SeededFaker(seed);
    }

    public long seed() {
        return seed;
    }

    /**
     * Generates a deterministic RFC 4122 version-4 {@link UUID}.
     */
    public UUID uuid() {
        long msb = random.nextLong();
        long lsb = random.nextLong();
        // Set version to 4
        msb = (msb & 0xffffffffffff0fffL) | 0x0000000000004000L;
        // Set variant to RFC 4122 (10xx)
        lsb = (lsb & 0x3fffffffffffffffL) | 0x8000000000000000L;
        return new UUID(msb, lsb);
    }

    /**
     * Generates a deterministic lowercase username (e.g. {@code alex_kim42}).
     */
    public String username() {
        String first = FIRST_NAMES[random.nextInt(FIRST_NAMES.length)];
        String last = LAST_NAMES[random.nextInt(LAST_NAMES.length)];
        int suffix = random.nextInt(1000);
        return first + "_" + last + suffix;
    }

    /**
     * Generates a deterministic email address using a curated test domain.
     */
    public String email() {
        String domain = EMAIL_DOMAINS[random.nextInt(EMAIL_DOMAINS.length)];
        return email(domain);
    }

    /**
     * Generates a deterministic email address under the given {@code domain}.
     */
    public String email(String domain) {
        Objects.requireNonNull(domain, "domain must not be null");
        String trimmed = domain.trim();
        if (trimmed.isEmpty() || trimmed.contains("@") || trimmed.contains(" ")) {
            throw new IllegalArgumentException("Invalid email domain: " + domain);
        }
        return username().replace('_', '.') + "@" + trimmed;
    }

    /**
     * Generates a deterministic IPv4 address with octets in {@code 1..254}.
     */
    public String ipv4() {
        int a = 1 + random.nextInt(223); // unicast A/B/C range (excludes 0, 127 adjusted below, 224+ multicast)
        if (a == 127) {
            a = 128;
        }
        int b = random.nextInt(256);
        int c = random.nextInt(256);
        int d = 1 + random.nextInt(254);
        return a + "." + b + "." + c + "." + d;
    }

    /**
     * Generates a deterministic RFC 1918 private IPv4 address ({@code 10.x.x.x}, {@code 172.16-31.x.x}, or {@code 192.168.x.x}).
     */
    public String ipv4Private() {
        int block = random.nextInt(3);
        return switch (block) {
            case 0 -> "10." + random.nextInt(256) + "." + random.nextInt(256) + "." + (1 + random.nextInt(254));
            case 1 -> "172." + (16 + random.nextInt(16)) + "." + random.nextInt(256) + "." + (1 + random.nextInt(254));
            default -> "192.168." + random.nextInt(256) + "." + (1 + random.nextInt(254));
        };
    }

    /**
     * Generates a deterministic {@link LocalDate} between {@code 2000-01-01} and {@code 2030-12-31} inclusive.
     */
    public LocalDate localDate() {
        return localDate(DEFAULT_START_DATE, DEFAULT_END_DATE);
    }

    /**
     * Generates a deterministic {@link LocalDate} within {@code [startInclusive, endInclusive]}.
     */
    public LocalDate localDate(LocalDate startInclusive, LocalDate endInclusive) {
        Objects.requireNonNull(startInclusive, "startInclusive must not be null");
        Objects.requireNonNull(endInclusive, "endInclusive must not be null");
        if (startInclusive.isAfter(endInclusive)) {
            throw new IllegalArgumentException("startInclusive (" + startInclusive + ") must not be after endInclusive (" + endInclusive + ")");
        }
        long startDay = startInclusive.toEpochDay();
        long endDay = endInclusive.toEpochDay();
        long span = endDay - startDay + 1L;
        long offset = Math.floorMod(random.nextLong(), span);
        return LocalDate.ofEpochDay(startDay + offset);
    }

    /**
     * Generates a deterministic {@link Instant} within {@code [startInclusive, endInclusive]}.
     */
    public Instant instant(Instant startInclusive, Instant endInclusive) {
        Objects.requireNonNull(startInclusive, "startInclusive must not be null");
        Objects.requireNonNull(endInclusive, "endInclusive must not be null");
        if (startInclusive.isAfter(endInclusive)) {
            throw new IllegalArgumentException("startInclusive must not be after endInclusive");
        }
        long startMs = startInclusive.toEpochMilli();
        long endMs = endInclusive.toEpochMilli();
        long span = endMs - startMs + 1L;
        long offset = Math.floorMod(random.nextLong(), span);
        return Instant.ofEpochMilli(startMs + offset);
    }

    /**
     * Uniformly selects a constant from an {@link Enum} type.
     */
    public <E extends Enum<E>> E enumValue(Class<E> enumClass) {
        Objects.requireNonNull(enumClass, "enumClass must not be null");
        E[] constants = enumClass.getEnumConstants();
        if (constants == null || constants.length == 0) {
            throw new IllegalArgumentException("Enum has no constants: " + enumClass.getName());
        }
        return constants[random.nextInt(constants.length)];
    }

    /**
     * Selects an enum constant according to the provided non-negative weights.
     * Constants are ordered deterministically by {@link Enum#ordinal()} regardless of input map iteration order.
     */
    public <E extends Enum<E>> E weightedEnumChoice(Map<E, Double> weights) {
        Objects.requireNonNull(weights, "weights must not be null");
        if (weights.isEmpty()) {
            throw new IllegalArgumentException("weights must not be empty");
        }
        List<Map.Entry<E, Double>> ordered = new ArrayList<>(weights.entrySet());
        ordered.sort(Comparator.comparingInt(e -> e.getKey().ordinal()));
        return selectWeighted(ordered);
    }

    /**
     * Selects an arbitrary value according to the provided non-negative weights (preserving map iteration order).
     */
    public <T> T weightedChoice(Map<T, Double> weights) {
        Objects.requireNonNull(weights, "weights must not be null");
        if (weights.isEmpty()) {
            throw new IllegalArgumentException("weights must not be empty");
        }
        return selectWeighted(new ArrayList<>(weights.entrySet()));
    }

    private <T> T selectWeighted(List<Map.Entry<T, Double>> entries) {
        double totalWeight = 0.0;
        for (Map.Entry<T, Double> entry : entries) {
            Objects.requireNonNull(entry.getKey(), "choice key must not be null");
            Double w = entry.getValue();
            if (w == null || Double.isNaN(w) || Double.isInfinite(w) || w < 0.0) {
                throw new IllegalArgumentException("Weight must be finite and non-negative: " + w);
            }
            totalWeight += w;
        }
        if (totalWeight <= 0.0) {
            throw new IllegalArgumentException("Sum of weights must be positive");
        }
        double target = random.nextDouble() * totalWeight;
        double cumulative = 0.0;
        T lastPositive = null;
        for (Map.Entry<T, Double> entry : entries) {
            double w = entry.getValue();
            if (w > 0.0) {
                lastPositive = entry.getKey();
                cumulative += w;
                if (target < cumulative) {
                    return entry.getKey();
                }
            }
        }
        return lastPositive;
    }
}
