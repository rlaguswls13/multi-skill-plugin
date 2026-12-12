package com.msp.prob.decaybloom;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.util.Arrays;
import java.util.Objects;

/**
 * Time-decaying rotating-window Bloom Filter that automatically expires old elements
 * across {@code N} circular time buckets driven by an injectable {@link Clock}.
 *
 * <p>Each bucket spans {@code bucketDuration}, giving a sliding membership window of
 * {@code [bucketCount - 1, bucketCount]} buckets. As time advances across bucket boundaries,
 * stale buckets are lazily cleared in {@code O(expiredBuckets)} time on the next read or write
 * (or explicitly via {@link #rotateIfNeeded()}).
 */
public final class TimeDecayingBloomFilter {

    private static final long HASH_SEED_1 = 0x517CC1B727220A95L;
    private static final long HASH_SEED_2 = 0x9E3779B97F4A7C15L;

    private final int bucketCount;
    private final long bucketDurationMillis;
    private final int bitsPerBucket;
    private final int wordsPerBucket;
    private final int hashFunctions;
    private final Clock clock;
    private final long[][] buckets;

    private long currentBucketIndex;

    private TimeDecayingBloomFilter(
            int bucketCount,
            long bucketDurationMillis,
            int bitsPerBucket,
            int hashFunctions,
            Clock clock) {
        this.bucketCount = bucketCount;
        this.bucketDurationMillis = bucketDurationMillis;
        this.bitsPerBucket = bitsPerBucket;
        this.wordsPerBucket = (bitsPerBucket + Long.SIZE - 1) / Long.SIZE;
        this.hashFunctions = hashFunctions;
        this.clock = clock;
        this.buckets = new long[bucketCount][wordsPerBucket];
        this.currentBucketIndex = Math.floorDiv(clock.millis(), bucketDurationMillis);
    }

    /**
     * Creates a {@link TimeDecayingBloomFilter} using {@link Clock#systemUTC()}.
     */
    public static TimeDecayingBloomFilter create(
            int bucketCount,
            Duration bucketDuration,
            long expectedInsertionsPerBucket,
            double falsePositiveRate) {
        return create(bucketCount, bucketDuration, expectedInsertionsPerBucket, falsePositiveRate, Clock.systemUTC());
    }

    /**
     * Creates a {@link TimeDecayingBloomFilter} with an injectable {@link Clock}.
     *
     * @param bucketCount                 number of circular time buckets (&ge; 2)
     * @param bucketDuration              positive duration of each time bucket (&ge; 1 ms)
     * @param expectedInsertionsPerBucket positive expected distinct insertions per bucket
     * @param falsePositiveRate           target overall false positive rate across all active buckets in {@code (0, 1)}
     * @param clock                       injectable clock source
     * @return a new {@link TimeDecayingBloomFilter}
     */
    public static TimeDecayingBloomFilter create(
            int bucketCount,
            Duration bucketDuration,
            long expectedInsertionsPerBucket,
            double falsePositiveRate,
            Clock clock) {
        if (bucketCount < 2) {
            throw new IllegalArgumentException("bucketCount must be >= 2");
        }
        Objects.requireNonNull(bucketDuration, "bucketDuration must not be null");
        long durationMillis = bucketDuration.toMillis();
        if (durationMillis <= 0L) {
            throw new IllegalArgumentException("bucketDuration must be >= 1 millisecond");
        }
        if (expectedInsertionsPerBucket <= 0L) {
            throw new IllegalArgumentException("expectedInsertionsPerBucket must be > 0");
        }
        if (!Double.isFinite(falsePositiveRate) || falsePositiveRate <= 0.0 || falsePositiveRate >= 1.0) {
            throw new IllegalArgumentException("falsePositiveRate must be in (0.0, 1.0)");
        }
        Objects.requireNonNull(clock, "clock must not be null");

        // Adjust per-bucket FPR so union of bucketCount buckets stays within overall falsePositiveRate
        double perBucketFpr = 1.0 - Math.pow(1.0 - falsePositiveRate, 1.0 / bucketCount);
        perBucketFpr = Math.max(1e-12, Math.min(0.5, perBucketFpr));

        double rawBits = (-expectedInsertionsPerBucket * Math.log(perBucketFpr)) / (Math.log(2.0) * Math.log(2.0));
        long bitsLong = Math.max(64L, (long) Math.ceil(rawBits));
        if (bitsLong > Integer.MAX_VALUE - 64) {
            throw new IllegalArgumentException("Requested per-bucket bit size exceeds maximum capacity");
        }
        int bitsPerBucket = (int) bitsLong;
        int k = (int) Math.round(((double) bitsPerBucket / expectedInsertionsPerBucket) * Math.log(2.0));
        k = Math.max(1, Math.min(24, k));

        return new TimeDecayingBloomFilter(bucketCount, durationMillis, bitsPerBucket, k, clock);
    }

    /**
     * Rotates and clears any expired buckets based on the current {@link Clock} timestamp.
     *
     * @return the number of buckets cleared during this rotation ({@code 0} to {@code bucketCount})
     */
    public int rotateIfNeeded() {
        long nowBucket = Math.floorDiv(clock.millis(), bucketDurationMillis);
        if (nowBucket <= currentBucketIndex) {
            return 0;
        }
        long steps = nowBucket - currentBucketIndex;
        int cleared;
        if (steps >= bucketCount) {
            for (long[] bucket : buckets) {
                Arrays.fill(bucket, 0L);
            }
            cleared = bucketCount;
        } else {
            int stepsInt = (int) steps;
            for (int i = 1; i <= stepsInt; i++) {
                int slot = Math.floorMod(currentBucketIndex + i, bucketCount);
                Arrays.fill(buckets[slot], 0L);
            }
            cleared = stepsInt;
        }
        currentBucketIndex = nowBucket;
        return cleared;
    }

    /**
     * Inserts a string into the current active time bucket.
     *
     * @param item non-null string
     */
    public void add(String item) {
        Objects.requireNonNull(item, "item must not be null");
        rotateIfNeeded();
        byte[] bytes = item.getBytes(StandardCharsets.UTF_8);
        long h1 = hashBytes(bytes, HASH_SEED_1);
        long h2 = hashBytes(bytes, HASH_SEED_2);

        long[] active = buckets[Math.floorMod(currentBucketIndex, bucketCount)];
        for (int i = 0; i < hashFunctions; i++) {
            int bit = bitIndex(h1, h2, i, bitsPerBucket);
            active[bit >>> 6] |= (1L << (bit & 63));
        }
    }

    /**
     * Tests whether the given string might have been inserted within the active sliding window.
     *
     * @param item non-null string
     * @return {@code true} if present in at least one non-expired bucket
     */
    public boolean mightContain(String item) {
        Objects.requireNonNull(item, "item must not be null");
        rotateIfNeeded();
        byte[] bytes = item.getBytes(StandardCharsets.UTF_8);
        long h1 = hashBytes(bytes, HASH_SEED_1);
        long h2 = hashBytes(bytes, HASH_SEED_2);

        for (int b = 0; b < bucketCount; b++) {
            if (bucketContains(buckets[b], h1, h2)) {
                return true;
            }
        }
        return false;
    }

    private boolean bucketContains(long[] bucket, long h1, long h2) {
        for (int i = 0; i < hashFunctions; i++) {
            int bit = bitIndex(h1, h2, i, bitsPerBucket);
            if ((bucket[bit >>> 6] & (1L << (bit & 63))) == 0L) {
                return false;
            }
        }
        return true;
    }

    /**
     * Clears all buckets immediately and aligns the active bucket with the current clock.
     */
    public void clear() {
        for (long[] bucket : buckets) {
            Arrays.fill(bucket, 0L);
        }
        currentBucketIndex = Math.floorDiv(clock.millis(), bucketDurationMillis);
    }

    /**
     * Returns the number of circular time buckets.
     */
    public int bucketCount() {
        return bucketCount;
    }

    /**
     * Returns the duration of each individual bucket.
     */
    public Duration bucketDuration() {
        return Duration.ofMillis(bucketDurationMillis);
    }

    /**
     * Returns the maximum retention window ({@code bucketCount * bucketDuration}).
     */
    public Duration windowDuration() {
        return Duration.ofMillis(Math.multiplyExact(bucketDurationMillis, bucketCount));
    }

    /**
     * Returns the number of hash probes per element per bucket.
     */
    public int hashFunctionCount() {
        return hashFunctions;
    }

    /**
     * Returns the number of bits allocated per bucket.
     */
    public int bitsPerBucket() {
        return bitsPerBucket;
    }

    /**
     * Returns the current monotonic bucket index based on the last rotation.
     */
    public long currentBucketIndex() {
        return currentBucketIndex;
    }

    private static int bitIndex(long h1, long h2, int i, int numBits) {
        long combined = h1 + i * h2;
        return (int) Long.remainderUnsigned(combined, numBits);
    }

    private static long hashBytes(byte[] bytes, long seed) {
        long h = seed ^ (bytes.length * 0x9E3779B97F4A7C15L);
        int i = 0;
        int len = bytes.length;
        while (i + 8 <= len) {
            long k = ((bytes[i] & 0xFFL))
                    | ((bytes[i + 1] & 0xFFL) << 8)
                    | ((bytes[i + 2] & 0xFFL) << 16)
                    | ((bytes[i + 3] & 0xFFL) << 24)
                    | ((bytes[i + 4] & 0xFFL) << 32)
                    | ((bytes[i + 5] & 0xFFL) << 40)
                    | ((bytes[i + 6] & 0xFFL) << 48)
                    | ((bytes[i + 7] & 0xFFL) << 56);
            h = mix64(h ^ mix64(k));
            i += 8;
        }
        long tail = 0L;
        int shift = 0;
        while (i < len) {
            tail |= (bytes[i++] & 0xFFL) << shift;
            shift += 8;
        }
        if (shift > 0) {
            h = mix64(h ^ mix64(tail));
        }
        return mix64(h);
    }

    private static long mix64(long z) {
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }
}
