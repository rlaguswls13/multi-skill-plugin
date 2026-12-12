package com.msp.test.fuzzmutator;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Random;

/**
 * Deterministic, seedable byte-level fuzzing mutator supporting bit-flips, byte insertions,
 * byte deletions, boundary-integer splicing ({@code 0x00}, {@code 0xFF}, {@code 0x7F}, {@code 0x80}),
 * and two-parent crossover mutations.
 */
public final class ByteFuzzMutator {

    /**
     * Interesting boundary byte values commonly triggering integer overflow, signedness,
     * and null-terminator parser edge cases.
     */
    public static final byte[] BOUNDARY_BYTES = new byte[]{
            0x00,
            (byte) 0xFF,
            0x7F,
            (byte) 0x80
    };

    private static final int DEFAULT_MAX_LENGTH = 65_536;

    private final long seed;
    private final int maxLength;
    private final Random random;

    public ByteFuzzMutator(long seed) {
        this(seed, DEFAULT_MAX_LENGTH);
    }

    public ByteFuzzMutator(long seed, int maxLength) {
        if (maxLength <= 0) {
            throw new IllegalArgumentException("maxLength must be positive: " + maxLength);
        }
        this.seed = seed;
        this.maxLength = maxLength;
        this.random = new Random(seed);
    }

    public static ByteFuzzMutator withSeed(long seed) {
        return new ByteFuzzMutator(seed);
    }

    public static ByteFuzzMutator withSeed(long seed, int maxLength) {
        return new ByteFuzzMutator(seed, maxLength);
    }

    public long seed() {
        return seed;
    }

    public int maxLength() {
        return maxLength;
    }

    /**
     * Flips a single random bit in a copy of {@code input}.
     * If {@code input} is empty, returns a 1-byte array with a single flipped bit.
     */
    public byte[] flipBit(byte[] input) {
        Objects.requireNonNull(input, "input must not be null");
        if (input.length == 0) {
            return new byte[]{(byte) (1 << random.nextInt(8))};
        }
        byte[] copy = Arrays.copyOf(input, input.length);
        int byteIdx = random.nextInt(copy.length);
        int bitMask = 1 << random.nextInt(8);
        copy[byteIdx] = (byte) (copy[byteIdx] ^ bitMask);
        return copy;
    }

    /**
     * Inserts a random byte at a random position in {@code input}.
     * If {@code input.length >= maxLength}, overwrites a random byte instead of growing beyond {@code maxLength}.
     */
    public byte[] insertByte(byte[] input) {
        Objects.requireNonNull(input, "input must not be null");
        byte randomByte = (byte) random.nextInt(256);
        if (input.length >= maxLength) {
            byte[] copy = Arrays.copyOf(input, input.length);
            copy[random.nextInt(copy.length)] = randomByte;
            return copy;
        }
        int pos = random.nextInt(input.length + 1);
        byte[] result = new byte[input.length + 1];
        System.arraycopy(input, 0, result, 0, pos);
        result[pos] = randomByte;
        System.arraycopy(input, pos, result, pos + 1, input.length - pos);
        return result;
    }

    /**
     * Deletes a byte at a random position in {@code input}. Returns an empty array if {@code input} is empty.
     */
    public byte[] deleteByte(byte[] input) {
        Objects.requireNonNull(input, "input must not be null");
        if (input.length == 0) {
            return new byte[0];
        }
        int pos = random.nextInt(input.length);
        byte[] result = new byte[input.length - 1];
        System.arraycopy(input, 0, result, 0, pos);
        System.arraycopy(input, pos + 1, result, pos, input.length - pos - 1);
        return result;
    }

    /**
     * Splices a boundary byte ({@code 0x00}, {@code 0xFF}, {@code 0x7F}, or {@code 0x80})
     * into a random position of {@code input}. If {@code input} is empty, returns a 1-byte boundary array.
     */
    public byte[] spliceBoundary(byte[] input) {
        Objects.requireNonNull(input, "input must not be null");
        byte boundary = BOUNDARY_BYTES[random.nextInt(BOUNDARY_BYTES.length)];
        if (input.length == 0) {
            return new byte[]{boundary};
        }
        byte[] copy = Arrays.copyOf(input, input.length);
        int pos = random.nextInt(copy.length);
        copy[pos] = boundary;
        return copy;
    }

    /**
     * Performs single-point crossover combining a prefix of {@code parentA} with a suffix of {@code parentB}.
     */
    public byte[] crossover(byte[] parentA, byte[] parentB) {
        Objects.requireNonNull(parentA, "parentA must not be null");
        Objects.requireNonNull(parentB, "parentB must not be null");
        if (parentA.length == 0 && parentB.length == 0) {
            return new byte[0];
        }
        if (parentA.length == 0) {
            return Arrays.copyOf(parentB, Math.min(parentB.length, maxLength));
        }
        if (parentB.length == 0) {
            return Arrays.copyOf(parentA, Math.min(parentA.length, maxLength));
        }
        int splitA = random.nextInt(parentA.length + 1);
        int splitB = random.nextInt(parentB.length + 1);
        int suffixLen = parentB.length - splitB;
        int totalLen = Math.min(splitA + suffixLen, maxLength);

        byte[] child = new byte[totalLen];
        int copyA = Math.min(splitA, totalLen);
        System.arraycopy(parentA, 0, child, 0, copyA);
        int copyB = totalLen - copyA;
        if (copyB > 0) {
            System.arraycopy(parentB, splitB, child, copyA, copyB);
        }
        return child;
    }

    /**
     * Applies one randomly chosen unary mutation operator and returns the mutated bytes.
     */
    public byte[] mutate(byte[] input) {
        return mutateWithDetails(input).data();
    }

    /**
     * Applies one randomly chosen unary mutation operator and returns a {@link MutationResult}.
     */
    public MutationResult mutateWithDetails(byte[] input) {
        Objects.requireNonNull(input, "input must not be null");
        int choice = random.nextInt(4);
        return switch (choice) {
            case 0 -> new MutationResult(flipBit(input), MutationOp.BIT_FLIP, seed);
            case 1 -> new MutationResult(insertByte(input), MutationOp.BYTE_INSERT, seed);
            case 2 -> new MutationResult(deleteByte(input), MutationOp.BYTE_DELETE, seed);
            default -> new MutationResult(spliceBoundary(input), MutationOp.BOUNDARY_SPLICE, seed);
        };
    }

    /**
     * Applies {@code rounds} stacked mutations in sequence ("havoc" mode).
     */
    public byte[] mutateHavoc(byte[] input, int rounds) {
        Objects.requireNonNull(input, "input must not be null");
        if (rounds < 0) {
            throw new IllegalArgumentException("rounds must not be negative: " + rounds);
        }
        byte[] current = Arrays.copyOf(input, input.length);
        for (int i = 0; i < rounds; i++) {
            current = mutate(current);
        }
        return current;
    }

    /**
     * Generates a deterministic corpus of {@code count} mutated samples from {@code seedInput}.
     */
    public List<byte[]> generateCorpus(byte[] seedInput, int count) {
        Objects.requireNonNull(seedInput, "seedInput must not be null");
        if (count < 0) {
            throw new IllegalArgumentException("count must not be negative: " + count);
        }
        List<byte[]> corpus = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            corpus.add(mutate(seedInput));
        }
        return corpus;
    }
}
