package com.msp.cloud.rollout;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Deterministic bucketing engine mapping {@code (experimentKey, userId)} to a consistent
 * integer bucket in {@code [0, 10000)} (0.01% granularity).
 *
 * <p>Guarantees:
 * <ul>
 *   <li><b>Determinism</b>: identical {@code (salt, experimentKey, userId)} always yields the same bucket.</li>
 *   <li><b>Monotonicity</b>: raising the rollout percentage never drops a previously included user.</li>
 *   <li><b>Experiment isolation</b>: hashing includes {@code experimentKey} so experiments do not correlate.</li>
 * </ul>
 */
public final class GradualRolloutHasher {

    /** Total number of buckets (0.01% per bucket). */
    public static final int TOTAL_BUCKETS = 10_000;

    private static final int MURMUR3_DEFAULT_SEED = 0x9747b28c;

    private final HashAlgorithm algorithm;
    private final String salt;

    private GradualRolloutHasher(HashAlgorithm algorithm, String salt) {
        this.algorithm = Objects.requireNonNull(algorithm, "algorithm must not be null");
        this.salt = salt == null ? "" : salt;
    }

    /** Creates a SHA-256 based rollout hasher with no extra salt. */
    public static GradualRolloutHasher sha256() {
        return new GradualRolloutHasher(HashAlgorithm.SHA_256, "");
    }

    /** Creates a MurmurHash3 (32-bit) based rollout hasher with no extra salt. */
    public static GradualRolloutHasher murmur3() {
        return new GradualRolloutHasher(HashAlgorithm.MURMUR3_32, "");
    }

    /** Creates a rollout hasher with the specified algorithm. */
    public static GradualRolloutHasher of(HashAlgorithm algorithm) {
        return new GradualRolloutHasher(algorithm, "");
    }

    /** Creates a rollout hasher with the specified algorithm and global salt. */
    public static GradualRolloutHasher of(HashAlgorithm algorithm, String salt) {
        return new GradualRolloutHasher(algorithm, salt);
    }

    public HashAlgorithm algorithm() {
        return algorithm;
    }

    public String salt() {
        return salt;
    }

    /**
     * Computes a deterministic bucket in {@code [0, 10000)} for the given experiment and user.
     */
    public int bucket(String experimentKey, String userId) {
        requireNonBlank(experimentKey, "experimentKey");
        requireNonBlank(userId, "userId");

        String input = salt.isEmpty()
                ? experimentKey + ":" + userId
                : salt + ":" + experimentKey + ":" + userId;
        byte[] bytes = input.getBytes(StandardCharsets.UTF_8);

        long unsignedHash = switch (algorithm) {
            case SHA_256 -> sha256Unsigned32(bytes);
            case MURMUR3_32 -> Integer.toUnsignedLong(murmur3_32(bytes, MURMUR3_DEFAULT_SEED));
        };
        return (int) (unsignedHash % TOTAL_BUCKETS);
    }

    /**
     * Evaluates whether {@code userId} is included in the given {@code percentage} rollout
     * ({@code 0.0} to {@code 100.0}, 0.01% granularity).
     */
    public boolean isInRollout(String experimentKey, String userId, double percentage) {
        return evaluateRollout(experimentKey, userId, percentage).included();
    }

    /**
     * Evaluates rollout inclusion and returns full bucket diagnostics.
     */
    public RolloutDecision evaluateRollout(String experimentKey, String userId, double percentage) {
        if (Double.isNaN(percentage) || Double.isInfinite(percentage) || percentage < 0.0 || percentage > 100.0) {
            throw new IllegalArgumentException("percentage must be in [0.0, 100.0], got: " + percentage);
        }
        int bucket = bucket(experimentKey, userId);
        int threshold = (int) Math.round(percentage * 100.0);
        return new RolloutDecision(bucket < threshold, bucket, threshold);
    }

    /**
     * Deterministically assigns a user to one of the weighted variants.
     *
     * <p>The sum of all {@link VariantWeight#weightBasisPoints()} must not exceed {@value #TOTAL_BUCKETS}.
     * If the sum is less than {@value #TOTAL_BUCKETS}, buckets above the sum return {@link Optional#empty()}.
     */
    public Optional<String> assignVariant(String experimentKey, String userId, List<VariantWeight> variants) {
        Objects.requireNonNull(variants, "variants must not be null");
        if (variants.isEmpty()) {
            throw new IllegalArgumentException("variants must not be empty");
        }

        int totalWeight = 0;
        Set<String> seen = new HashSet<>();
        for (VariantWeight vw : variants) {
            Objects.requireNonNull(vw, "variant entry must not be null");
            if (!seen.add(vw.variantName())) {
                throw new IllegalArgumentException("Duplicate variantName: " + vw.variantName());
            }
            totalWeight += vw.weightBasisPoints();
            if (totalWeight > TOTAL_BUCKETS) {
                throw new IllegalArgumentException(
                        "Total variant weight exceeds " + TOTAL_BUCKETS + " basis points: " + totalWeight);
            }
        }

        int bucket = bucket(experimentKey, userId);
        int cumulative = 0;
        for (VariantWeight vw : variants) {
            cumulative += vw.weightBasisPoints();
            if (bucket < cumulative) {
                return Optional.of(vw.variantName());
            }
        }
        return Optional.empty();
    }

    /**
     * Convenience overload accepting variant percentages (e.g., {@code Map.of("A", 50.0, "B", 30.0, "C", 20.0)}).
     * Use an ordered map such as {@link java.util.LinkedHashMap} for deterministic boundary ordering.
     */
    public Optional<String> assignVariantByPercent(
            String experimentKey, String userId, Map<String, Double> variantPercentages) {
        Objects.requireNonNull(variantPercentages, "variantPercentages must not be null");
        List<VariantWeight> weights = new ArrayList<>(variantPercentages.size());
        for (Map.Entry<String, Double> entry : variantPercentages.entrySet()) {
            Objects.requireNonNull(entry.getValue(), "percentage for variant " + entry.getKey() + " must not be null");
            weights.add(VariantWeight.ofPercent(entry.getKey(), entry.getValue()));
        }
        return assignVariant(experimentKey, userId, weights);
    }

    /**
     * Pure Java 21 implementation of MurmurHash3 (x86 32-bit).
     */
    public static int murmur3_32(byte[] data, int seed) {
        Objects.requireNonNull(data, "data must not be null");
        final int c1 = 0xcc9e2d51;
        final int c2 = 0x1b873593;
        final int len = data.length;
        int h1 = seed;
        int roundedEnd = len & 0xfffffffc;

        for (int i = 0; i < roundedEnd; i += 4) {
            int k1 = (data[i] & 0xff)
                    | ((data[i + 1] & 0xff) << 8)
                    | ((data[i + 2] & 0xff) << 16)
                    | ((data[i + 3] & 0xff) << 24);
            k1 *= c1;
            k1 = Integer.rotateLeft(k1, 15);
            k1 *= c2;

            h1 ^= k1;
            h1 = Integer.rotateLeft(h1, 13);
            h1 = h1 * 5 + 0xe6546b64;
        }

        int k1 = 0;
        switch (len & 0x03) {
            case 3 -> {
                k1 = (data[roundedEnd + 2] & 0xff) << 16;
                k1 |= (data[roundedEnd + 1] & 0xff) << 8;
                k1 |= (data[roundedEnd] & 0xff);
                k1 *= c1;
                k1 = Integer.rotateLeft(k1, 15);
                k1 *= c2;
                h1 ^= k1;
            }
            case 2 -> {
                k1 = (data[roundedEnd + 1] & 0xff) << 8;
                k1 |= (data[roundedEnd] & 0xff);
                k1 *= c1;
                k1 = Integer.rotateLeft(k1, 15);
                k1 *= c2;
                h1 ^= k1;
            }
            case 1 -> {
                k1 = (data[roundedEnd] & 0xff);
                k1 *= c1;
                k1 = Integer.rotateLeft(k1, 15);
                k1 *= c2;
                h1 ^= k1;
            }
            default -> {
                // no tail bytes
            }
        }

        h1 ^= len;
        h1 ^= (h1 >>> 16);
        h1 *= 0x85ebca6b;
        h1 ^= (h1 >>> 13);
        h1 *= 0xc2b2ae35;
        h1 ^= (h1 >>> 16);
        return h1;
    }

    private static long sha256Unsigned32(byte[] data) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(data);
            return ((long) (digest[0] & 0xff) << 24)
                    | ((long) (digest[1] & 0xff) << 16)
                    | ((long) (digest[2] & 0xff) << 8)
                    | (long) (digest[3] & 0xff);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 algorithm unavailable", e);
        }
    }

    private static void requireNonBlank(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
    }
}
