package com.msp.bin.deltazigzag;

import java.io.ByteArrayOutputStream;
import java.util.Objects;

/**
 * Pure Java 21 time-series integer and long compressor/decompressor combining
 * Delta encoding, ZigZag signed-to-unsigned mapping, and LEB128 Varint packing.
 *
 * <p>Uses two's-complement delta wraparound so full 32-bit ({@code Integer.MIN_VALUE}..{@code Integer.MAX_VALUE})
 * and 64-bit ({@code Long.MIN_VALUE}..{@code Long.MAX_VALUE}) ranges round-trip losslessly.</p>
 */
public final class DeltaZigZagCodec {

    private DeltaZigZagCodec() {
    }

    /**
     * Encodes a signed 32-bit integer into an unsigned ZigZag representation
     * where small negative and positive numbers map to small unsigned values.
     */
    public static int zigZagEncode(int value) {
        return (value << 1) ^ (value >> 31);
    }

    /**
     * Decodes a 32-bit ZigZag-encoded integer back to its original signed value.
     */
    public static int zigZagDecode(int encoded) {
        return (encoded >>> 1) ^ -(encoded & 1);
    }

    /**
     * Encodes a signed 64-bit long into an unsigned ZigZag representation.
     */
    public static long zigZagEncode(long value) {
        return (value << 1) ^ (value >> 63);
    }

    /**
     * Decodes a 64-bit ZigZag-encoded long back to its original signed value.
     */
    public static long zigZagDecode(long encoded) {
        return (encoded >>> 1) ^ -(encoded & 1L);
    }

    /**
     * Compresses an array of 32-bit integers using Delta + ZigZag + unsigned Varint encoding.
     *
     * @param values input integer sequence
     * @return compact binary representation
     */
    public static byte[] encodeInts(int[] values) {
        Objects.requireNonNull(values, "values must not be null");
        ByteArrayOutputStream out = new ByteArrayOutputStream(Math.max(16, values.length * 2));
        writeUnsignedVarInt(out, values.length);

        int prev = 0;
        for (int v : values) {
            int delta = v - prev;
            writeUnsignedVarInt(out, zigZagEncode(delta));
            prev = v;
        }
        return out.toByteArray();
    }

    /**
     * Decompresses a byte array produced by {@link #encodeInts(int[])}.
     *
     * @param encoded compressed bytes
     * @return reconstructed integer array
     * @throws IllegalArgumentException if the input is truncated, malformed, or has trailing bytes
     */
    public static int[] decodeInts(byte[] encoded) {
        Objects.requireNonNull(encoded, "encoded must not be null");
        if (encoded.length == 0) {
            throw new IllegalArgumentException("Encoded byte array must not be empty");
        }

        Cursor cursor = new Cursor(encoded);
        int count = readUnsignedVarInt(cursor);
        if (count < 0) {
            throw new IllegalArgumentException("Invalid negative element count: " + count);
        }
        int[] result = new int[count];

        int prev = 0;
        for (int i = 0; i < count; i++) {
            int zz = readUnsignedVarInt(cursor);
            int delta = zigZagDecode(zz);
            prev = prev + delta;
            result[i] = prev;
        }

        if (cursor.pos != encoded.length) {
            throw new IllegalArgumentException(
                    "Unexpected trailing bytes after decoding ints: " + (encoded.length - cursor.pos));
        }
        return result;
    }

    /**
     * Compresses an array of 64-bit longs using Delta + ZigZag + unsigned Varint encoding.
     *
     * @param values input long sequence (e.g., epoch millisecond timestamps or monotonic counters)
     * @return compact binary representation
     */
    public static byte[] encodeLongs(long[] values) {
        Objects.requireNonNull(values, "values must not be null");
        ByteArrayOutputStream out = new ByteArrayOutputStream(Math.max(16, values.length * 3));
        writeUnsignedVarInt(out, values.length);

        long prev = 0L;
        for (long v : values) {
            long delta = v - prev;
            writeUnsignedVarLong(out, zigZagEncode(delta));
            prev = v;
        }
        return out.toByteArray();
    }

    /**
     * Decompresses a byte array produced by {@link #encodeLongs(long[])}.
     *
     * @param encoded compressed bytes
     * @return reconstructed long array
     * @throws IllegalArgumentException if the input is truncated, malformed, or has trailing bytes
     */
    public static long[] decodeLongs(byte[] encoded) {
        Objects.requireNonNull(encoded, "encoded must not be null");
        if (encoded.length == 0) {
            throw new IllegalArgumentException("Encoded byte array must not be empty");
        }

        Cursor cursor = new Cursor(encoded);
        int count = readUnsignedVarInt(cursor);
        if (count < 0) {
            throw new IllegalArgumentException("Invalid negative element count: " + count);
        }
        long[] result = new long[count];

        long prev = 0L;
        for (int i = 0; i < count; i++) {
            long zz = readUnsignedVarLong(cursor);
            long delta = zigZagDecode(zz);
            prev = prev + delta;
            result[i] = prev;
        }

        if (cursor.pos != encoded.length) {
            throw new IllegalArgumentException(
                    "Unexpected trailing bytes after decoding longs: " + (encoded.length - cursor.pos));
        }
        return result;
    }

    private static void writeUnsignedVarInt(ByteArrayOutputStream out, int value) {
        int v = value;
        while ((v & ~0x7F) != 0) {
            out.write((v & 0x7F) | 0x80);
            v >>>= 7;
        }
        out.write(v);
    }

    private static void writeUnsignedVarLong(ByteArrayOutputStream out, long value) {
        long v = value;
        while ((v & ~0x7FL) != 0L) {
            out.write((int) ((v & 0x7FL) | 0x80L));
            v >>>= 7;
        }
        out.write((int) v);
    }

    private static int readUnsignedVarInt(Cursor cursor) {
        int result = 0;
        int shift = 0;
        while (true) {
            if (cursor.pos >= cursor.data.length) {
                throw new IllegalArgumentException("Truncated varint at byte offset " + cursor.pos);
            }
            int b = cursor.data[cursor.pos++] & 0xFF;
            if (shift == 28 && (b & 0xF0) != 0) {
                throw new IllegalArgumentException("Varint32 overflow at byte offset " + (cursor.pos - 1));
            }
            result |= (b & 0x7F) << shift;
            if ((b & 0x80) == 0) {
                return result;
            }
            shift += 7;
            if (shift >= 35) {
                throw new IllegalArgumentException("Overlong varint32 at byte offset " + cursor.pos);
            }
        }
    }

    private static long readUnsignedVarLong(Cursor cursor) {
        long result = 0L;
        int shift = 0;
        while (true) {
            if (cursor.pos >= cursor.data.length) {
                throw new IllegalArgumentException("Truncated varlong at byte offset " + cursor.pos);
            }
            int b = cursor.data[cursor.pos++] & 0xFF;
            if (shift == 63 && (b & 0xFE) != 0) {
                throw new IllegalArgumentException("Varint64 overflow at byte offset " + (cursor.pos - 1));
            }
            result |= (long) (b & 0x7F) << shift;
            if ((b & 0x80) == 0) {
                return result;
            }
            shift += 7;
            if (shift >= 70) {
                throw new IllegalArgumentException("Overlong varint64 at byte offset " + cursor.pos);
            }
        }
    }

    private static final class Cursor {
        final byte[] data;
        int pos;

        Cursor(byte[] data) {
            this.data = data;
        }
    }
}
