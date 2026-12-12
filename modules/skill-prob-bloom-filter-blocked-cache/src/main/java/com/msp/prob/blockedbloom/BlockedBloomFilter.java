package com.msp.prob.blockedbloom;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Objects;

/**
 * Cache-line-aligned Blocked Bloom Filter (Putze, Sanders, Singler, 2007).
 *
 * <p>Partitions the bit array into independent <strong>512-bit (64-byte / 8-{@code long})</strong>
 * blocks matching a standard CPU L1 cache line. Each key is mapped to a single block, and all
 * {@code k} bit probes occur strictly within that 64-byte block, reducing L1/L2 cache misses per
 * lookup from {@code O(k)} to {@code O(1)}.
 */
public final class BlockedBloomFilter {

    /** Number of {@code long} words per cache-line block (8 * 8 = 64 bytes). */
    public static final int WORDS_PER_BLOCK = 8;

    /** Number of bits per cache-line block (8 * 64 = 512 bits). */
    public static final int BITS_PER_BLOCK = WORDS_PER_BLOCK * Long.SIZE;

    /** Number of bytes per cache-line block (64 bytes). */
    public static final int BYTES_PER_BLOCK = WORDS_PER_BLOCK * Long.BYTES;

    private static final int BIT_MASK = BITS_PER_BLOCK - 1;
    private static final long HASH_SEED_2 = 0x9E3779B97F4A7C15L;
    private static final long STEP_MIX = 0xBF58476D1CE4E5B9L;

    private final int blockCount;
    private final int hashFunctions;
    private final long[] words;

    private BlockedBloomFilter(int blockCount, int hashFunctions, long[] words) {
        this.blockCount = blockCount;
        this.hashFunctions = hashFunctions;
        this.words = words;
    }

    /**
     * Creates a Blocked Bloom Filter sized for the expected number of insertions and target FPR.
     *
     * @param expectedInsertions positive expected number of distinct elements
     * @param falsePositiveRate  target false positive probability in {@code (0.0, 1.0)}
     * @return a new empty {@link BlockedBloomFilter}
     */
    public static BlockedBloomFilter create(long expectedInsertions, double falsePositiveRate) {
        if (expectedInsertions <= 0L) {
            throw new IllegalArgumentException("expectedInsertions must be > 0");
        }
        if (!Double.isFinite(falsePositiveRate) || falsePositiveRate <= 0.0 || falsePositiveRate >= 1.0) {
            throw new IllegalArgumentException("falsePositiveRate must be in (0.0, 1.0)");
        }

        // Standard Bloom sizing with a ~12% margin to compensate for per-block Poisson variance
        double rawBits = (-expectedInsertions * Math.log(falsePositiveRate)) / (Math.log(2.0) * Math.log(2.0));
        long adjustedBits = Math.max(BITS_PER_BLOCK, (long) Math.ceil(rawBits * 1.12));
        long blocksLong = (adjustedBits + BITS_PER_BLOCK - 1) / BITS_PER_BLOCK;
        if (blocksLong > Integer.MAX_VALUE / WORDS_PER_BLOCK) {
            throw new IllegalArgumentException("Requested filter exceeds maximum array capacity");
        }
        int blocks = (int) Math.max(1L, blocksLong);
        long totalBits = (long) blocks * BITS_PER_BLOCK;
        int k = (int) Math.round(((double) totalBits / expectedInsertions) * Math.log(2.0));
        k = Math.max(1, Math.min(16, k));

        return new BlockedBloomFilter(blocks, k, new long[blocks * WORDS_PER_BLOCK]);
    }

    /**
     * Creates a Blocked Bloom Filter with an explicit number of 512-bit blocks and hash probes.
     *
     * @param blockCount    positive number of 64-byte blocks
     * @param hashFunctions number of intra-block bit probes in {@code [1, 32]}
     * @return a new empty {@link BlockedBloomFilter}
     */
    public static BlockedBloomFilter withBlocks(int blockCount, int hashFunctions) {
        if (blockCount <= 0 || blockCount > Integer.MAX_VALUE / WORDS_PER_BLOCK) {
            throw new IllegalArgumentException("blockCount must be positive and fit in memory");
        }
        if (hashFunctions <= 0 || hashFunctions > 32) {
            throw new IllegalArgumentException("hashFunctions must be in [1, 32]");
        }
        return new BlockedBloomFilter(blockCount, hashFunctions, new long[blockCount * WORDS_PER_BLOCK]);
    }

    /**
     * Inserts a UTF-8 string into the filter.
     *
     * @param item non-null string
     * @return {@code true} if at least one bit flipped from 0 to 1
     */
    public boolean add(String item) {
        Objects.requireNonNull(item, "item must not be null");
        return add(item.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * Inserts a byte array into the filter.
     *
     * @param bytes non-null byte array
     * @return {@code true} if at least one bit flipped from 0 to 1
     */
    public boolean add(byte[] bytes) {
        Objects.requireNonNull(bytes, "bytes must not be null");
        long h1 = hashBytes(bytes, 0x517CC1B727220A95L);
        long h2 = hashBytes(bytes, HASH_SEED_2);

        int blockBase = selectBlockBase(h1);
        long pos = h2;
        long step = mix64(h1 ^ STEP_MIX) | 1L;

        boolean changed = false;
        for (int i = 0; i < hashFunctions; i++) {
            int bit = (int) (pos & BIT_MASK);
            int wordIdx = blockBase + (bit >>> 6);
            long mask = 1L << (bit & 63);
            if ((words[wordIdx] & mask) == 0L) {
                words[wordIdx] |= mask;
                changed = true;
            }
            pos += step;
        }
        return changed;
    }

    /**
     * Tests whether the given string might have been inserted into this filter.
     */
    public boolean mightContain(String item) {
        Objects.requireNonNull(item, "item must not be null");
        return mightContain(item.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * Tests whether the given byte array might have been inserted into this filter.
     */
    public boolean mightContain(byte[] bytes) {
        Objects.requireNonNull(bytes, "bytes must not be null");
        long h1 = hashBytes(bytes, 0x517CC1B727220A95L);
        long h2 = hashBytes(bytes, HASH_SEED_2);

        int blockBase = selectBlockBase(h1);
        long pos = h2;
        long step = mix64(h1 ^ STEP_MIX) | 1L;

        for (int i = 0; i < hashFunctions; i++) {
            int bit = (int) (pos & BIT_MASK);
            int wordIdx = blockBase + (bit >>> 6);
            long mask = 1L << (bit & 63);
            if ((words[wordIdx] & mask) == 0L) {
                return false;
            }
            pos += step;
        }
        return true;
    }

    /**
     * Returns a new {@link BlockedBloomFilter} representing the bitwise union of this filter and {@code other}.
     *
     * @param other another filter with identical {@code blockCount} and {@code hashFunctions}
     * @return merged filter
     */
    public BlockedBloomFilter merge(BlockedBloomFilter other) {
        Objects.requireNonNull(other, "other must not be null");
        if (this.blockCount != other.blockCount || this.hashFunctions != other.hashFunctions) {
            throw new IllegalArgumentException(
                    "Incompatible BlockedBloomFilter dimensions: (" + this.blockCount + ", " + this.hashFunctions
                            + ") vs (" + other.blockCount + ", " + other.hashFunctions + ")");
        }
        long[] merged = new long[this.words.length];
        for (int i = 0; i < merged.length; i++) {
            merged[i] = this.words[i] | other.words[i];
        }
        return new BlockedBloomFilter(this.blockCount, this.hashFunctions, merged);
    }

    /**
     * Resets all bits in this filter to zero.
     */
    public void clear() {
        Arrays.fill(words, 0L);
    }

    /**
     * Returns the number of 512-bit (64-byte) cache-line blocks.
     */
    public int blockCount() {
        return blockCount;
    }

    /**
     * Returns the number of intra-block hash probes per element.
     */
    public int hashFunctionCount() {
        return hashFunctions;
    }

    /**
     * Returns the total number of bits ({@code blockCount * 512}).
     */
    public long bitSize() {
        return (long) blockCount * BITS_PER_BLOCK;
    }

    /**
     * Returns the number of bits per block (always 512).
     */
    public int blockBits() {
        return BITS_PER_BLOCK;
    }

    /**
     * Returns the number of bytes per block (always 64).
     */
    public int blockBytes() {
        return BYTES_PER_BLOCK;
    }

    /**
     * Returns the backing bit-array memory size in bytes ({@code blockCount * 64}).
     */
    public long memoryBytes() {
        return (long) blockCount * BYTES_PER_BLOCK;
    }

    /**
     * Estimates the number of distinct elements currently stored using the Swamidass-Baldi formula.
     */
    public long approximateElementCount() {
        long setBits = 0L;
        for (long word : words) {
            setBits += Long.bitCount(word);
        }
        long m = bitSize();
        if (setBits == 0L) {
            return 0L;
        }
        if (setBits >= m) {
            return Long.MAX_VALUE;
        }
        double estimate = -((double) m / hashFunctions) * Math.log(1.0 - ((double) setBits / m));
        return Math.round(estimate);
    }

    private int selectBlockBase(long h1) {
        int blockIdx = (int) ((((h1 >>> 32) & 0xFFFFFFFFL) * blockCount) >>> 32);
        return blockIdx * WORDS_PER_BLOCK;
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
