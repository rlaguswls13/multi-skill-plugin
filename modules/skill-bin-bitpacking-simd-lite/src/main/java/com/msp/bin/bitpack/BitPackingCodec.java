package com.msp.bin.bitpack;

import java.util.Objects;

/**
 * Pure Java 21 fixed bit-width ({@code 1..31} bits) non-negative {@code int[]} bit-packer
 * and unpacker with automatic minimum bit-width calculation and zero runtime dependencies.
 * <p>
 * Framed wire format:
 * <ol>
 *   <li>4-byte big-endian element count</li>
 *   <li>1-byte bit-width ({@code 0} for empty array, {@code 1..31} for non-empty arrays)</li>
 *   <li>LSB-first tightly packed bytes of length {@code ceil((long) count * bitWidth / 8)}</li>
 * </ol>
 */
public final class BitPackingCodec {

    private static final int MIN_BIT_WIDTH = 1;
    private static final int MAX_BIT_WIDTH = 31;
    private static final int HEADER_BYTES = 5;

    private BitPackingCodec() {
    }

    /**
     * Computes the minimum fixed bit-width in {@code 1..31} required to represent all
     * non-negative integers in {@code values} (or {@code 0} if {@code values} is empty).
     *
     * @param values non-negative integer array
     * @return minimum bit width ({@code 0} if empty, otherwise {@code 1..31})
     */
    public static int minBitWidth(int[] values) {
        Objects.requireNonNull(values, "values must not be null");
        if (values.length == 0) {
            return 0;
        }
        int orAll = 0;
        for (int i = 0; i < values.length; i++) {
            int v = values[i];
            if (v < 0) {
                throw new IllegalArgumentException("Negative value at index " + i + ": " + v);
            }
            orAll |= v;
        }
        if (orAll == 0) {
            return 1;
        }
        return 32 - Integer.numberOfLeadingZeros(orAll);
    }

    /**
     * Packs {@code values} using the automatically calculated minimum bit-width,
     * prefixed with a 5-byte header ({@code count + bitWidth}).
     *
     * @param values non-negative integer array
     * @return framed bit-packed byte array
     */
    public static byte[] pack(int[] values) {
        int bitWidth = minBitWidth(values);
        return pack(values, bitWidth);
    }

    /**
     * Packs {@code values} using an explicit fixed {@code bitWidth} ({@code 1..31}, or {@code 0} for empty),
     * prefixed with a 5-byte header ({@code count + bitWidth}).
     *
     * @param values   non-negative integer array
     * @param bitWidth fixed bit width per element
     * @return framed bit-packed byte array
     */
    public static byte[] pack(int[] values, int bitWidth) {
        Objects.requireNonNull(values, "values must not be null");
        int count = values.length;
        if (count == 0) {
            if (bitWidth < 0 || bitWidth > MAX_BIT_WIDTH) {
                throw new IllegalArgumentException("bitWidth must be in 0..31, got: " + bitWidth);
            }
            return new byte[]{0, 0, 0, 0, (byte) bitWidth};
        }

        byte[] raw = packRaw(values, bitWidth);
        byte[] framed = new byte[HEADER_BYTES + raw.length];
        framed[0] = (byte) ((count >>> 24) & 0xFF);
        framed[1] = (byte) ((count >>> 16) & 0xFF);
        framed[2] = (byte) ((count >>> 8) & 0xFF);
        framed[3] = (byte) (count & 0xFF);
        framed[4] = (byte) bitWidth;
        System.arraycopy(raw, 0, framed, HEADER_BYTES, raw.length);
        return framed;
    }

    /**
     * Unpacks a framed bit-packed byte array produced by {@link #pack(int[])} or {@link #pack(int[], int)}.
     *
     * @param packed framed bit-packed byte array
     * @return restored {@code int[]} array
     */
    public static int[] unpack(byte[] packed) {
        Objects.requireNonNull(packed, "packed must not be null");
        if (packed.length < HEADER_BYTES) {
            throw new IllegalArgumentException("Truncated bit-pack header: expected at least 5 bytes");
        }
        int count = ((packed[0] & 0xFF) << 24)
                | ((packed[1] & 0xFF) << 16)
                | ((packed[2] & 0xFF) << 8)
                | (packed[3] & 0xFF);
        int bitWidth = packed[4] & 0xFF;

        if (count < 0) {
            throw new IllegalArgumentException("Invalid negative element count: " + count);
        }
        if (count == 0) {
            if (packed.length != HEADER_BYTES) {
                throw new IllegalArgumentException("Unexpected trailing bytes for empty bit-packed payload");
            }
            return new int[0];
        }
        if (bitWidth < MIN_BIT_WIDTH || bitWidth > MAX_BIT_WIDTH) {
            throw new IllegalArgumentException("Invalid bitWidth in header: " + bitWidth);
        }

        int expectedRawBytes = packedByteLength(count, bitWidth);
        if (packed.length != HEADER_BYTES + expectedRawBytes) {
            throw new IllegalArgumentException(
                    "Packed length mismatch: expected " + (HEADER_BYTES + expectedRawBytes) + ", got " + packed.length);
        }

        return unpackRawRange(packed, HEADER_BYTES, count, bitWidth);
    }

    /**
     * Packs {@code values} into a headerless tightly packed byte array using {@code bitWidth} bits per integer.
     *
     * @param values   non-negative integer array
     * @param bitWidth fixed bit width in {@code 1..31}
     * @return tightly packed bytes of length {@code ceil((long) values.length * bitWidth / 8)}
     */
    public static byte[] packRaw(int[] values, int bitWidth) {
        Objects.requireNonNull(values, "values must not be null");
        if (bitWidth < MIN_BIT_WIDTH || bitWidth > MAX_BIT_WIDTH) {
            throw new IllegalArgumentException("bitWidth must be in 1..31, got: " + bitWidth);
        }
        int count = values.length;
        if (count == 0) {
            return new byte[0];
        }

        int maxVal = (bitWidth == 31) ? Integer.MAX_VALUE : ((1 << bitWidth) - 1);
        byte[] out = new byte[packedByteLength(count, bitWidth)];
        int outPos = 0;

        long bitBuf = 0L;
        int bitCount = 0;

        for (int i = 0; i < count; i++) {
            int v = values[i];
            if (v < 0 || v > maxVal) {
                throw new IllegalArgumentException(
                        "Value " + v + " at index " + i + " does not fit in " + bitWidth + " bits (0.." + maxVal + ")");
            }
            bitBuf |= ((long) v) << bitCount;
            bitCount += bitWidth;
            while (bitCount >= 8) {
                out[outPos++] = (byte) (bitBuf & 0xFFL);
                bitBuf >>>= 8;
                bitCount -= 8;
            }
        }
        if (bitCount > 0) {
            out[outPos] = (byte) (bitBuf & 0xFFL);
        }
        return out;
    }

    /**
     * Unpacks {@code count} integers of {@code bitWidth} bits each from a headerless byte array.
     *
     * @param packed   raw bit-packed bytes
     * @param count    number of integers to unpack
     * @param bitWidth fixed bit width in {@code 1..31}
     * @return unpacked {@code int[]} array
     */
    public static int[] unpackRaw(byte[] packed, int count, int bitWidth) {
        Objects.requireNonNull(packed, "packed must not be null");
        if (count < 0) {
            throw new IllegalArgumentException("count must be >= 0, got: " + count);
        }
        if (bitWidth < MIN_BIT_WIDTH || bitWidth > MAX_BIT_WIDTH) {
            throw new IllegalArgumentException("bitWidth must be in 1..31, got: " + bitWidth);
        }
        if (count == 0) {
            return new int[0];
        }
        int requiredBytes = packedByteLength(count, bitWidth);
        if (packed.length < requiredBytes) {
            throw new IllegalArgumentException(
                    "Insufficient packed bytes: required " + requiredBytes + ", got " + packed.length);
        }
        return unpackRawRange(packed, 0, count, bitWidth);
    }

    /**
     * Returns the exact byte count required to store {@code count} integers at {@code bitWidth} bits each.
     */
    public static int packedByteLength(int count, int bitWidth) {
        if (count < 0 || bitWidth < 0 || bitWidth > MAX_BIT_WIDTH) {
            throw new IllegalArgumentException("Invalid count=" + count + ", bitWidth=" + bitWidth);
        }
        long totalBits = (long) count * bitWidth;
        return (int) ((totalBits + 7L) >>> 3);
    }

    private static int[] unpackRawRange(byte[] packed, int offset, int count, int bitWidth) {
        int[] out = new int[count];
        long mask = (1L << bitWidth) - 1L;
        int inPos = offset;
        long bitBuf = 0L;
        int bitCount = 0;

        for (int i = 0; i < count; i++) {
            while (bitCount < bitWidth) {
                bitBuf |= ((long) (packed[inPos++] & 0xFF)) << bitCount;
                bitCount += 8;
            }
            out[i] = (int) (bitBuf & mask);
            bitBuf >>>= bitWidth;
            bitCount -= bitWidth;
        }
        return out;
    }
}
