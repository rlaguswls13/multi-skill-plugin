package com.msp.bin.elias;

import java.io.ByteArrayOutputStream;
import java.util.Objects;

/**
 * Pure Java 21 bit-level variable-length integer stream codec supporting:
 * <ul>
 *     <li><b>Elias Gamma</b> coding for positive integers ({@code >= 1})</li>
 *     <li><b>Elias Delta</b> coding for positive integers ({@code >= 1})</li>
 *     <li><b>Golomb-Rice</b> coding ({@code M = 2^k}, {@code 0 <= k <= 30}) for non-negative integers ({@code >= 0})</li>
 *     <li><b>General Golomb</b> coding ({@code M >= 1}) using truncated binary remainders for non-negative integers ({@code >= 0})</li>
 * </ul>
 * <p>All bitstreams are MSB-first and prefixed with a compact big-endian header so every encoded
 * byte array is self-describing and safely round-trips empty arrays as well as arbitrary lengths.</p>
 */
public final class EliasGolombCodec {

    private static final int MAX_UNARY_QUOTIENT = 1_000_000;

    private EliasGolombCodec() {
    }

    // -------------------------------------------------------------------------
    // Elias Gamma (values >= 1)
    // -------------------------------------------------------------------------

    /**
     * Returns the canonical Elias Gamma bit string for a single positive integer ({@code value >= 1}).
     */
    public static String encodeGammaBits(int value) {
        if (value <= 0) {
            throw new IllegalArgumentException("Elias Gamma requires positive integer (>= 1), got: " + value);
        }
        int n = 31 - Integer.numberOfLeadingZeros(value);
        StringBuilder sb = new StringBuilder(2 * n + 1);
        for (int i = 0; i < n; i++) {
            sb.append('0');
        }
        sb.append(Integer.toBinaryString(value));
        return sb.toString();
    }

    /**
     * Encodes an array of positive integers ({@code >= 1}) using Elias Gamma coding.
     * Wire format: {@code [4B big-endian count][MSB-first Elias Gamma bitstream]}.
     */
    public static byte[] encodeGamma(int[] values) {
        Objects.requireNonNull(values, "values must not be null");
        BitWriter writer = new BitWriter();
        writer.writeInt32(values.length);
        for (int v : values) {
            if (v <= 0) {
                throw new IllegalArgumentException("Elias Gamma requires positive integer (>= 1), got: " + v);
            }
            writeGammaValue(writer, v);
        }
        return writer.toByteArray();
    }

    /**
     * Decodes an Elias Gamma encoded byte array back into positive integers.
     */
    public static int[] decodeGamma(byte[] encoded) {
        Objects.requireNonNull(encoded, "encoded must not be null");
        if (encoded.length < 4) {
            throw new IllegalArgumentException("Truncated Elias Gamma stream: missing 4-byte count header");
        }
        BitReader reader = new BitReader(encoded);
        int count = reader.readInt32();
        if (count < 0) {
            throw new IllegalArgumentException("Negative element count in Elias Gamma stream: " + count);
        }
        int[] out = new int[count];
        for (int i = 0; i < count; i++) {
            out[i] = readGammaValue(reader);
        }
        return out;
    }

    // -------------------------------------------------------------------------
    // Elias Delta (values >= 1)
    // -------------------------------------------------------------------------

    /**
     * Returns the canonical Elias Delta bit string for a single positive integer ({@code value >= 1}).
     */
    public static String encodeDeltaBits(int value) {
        if (value <= 0) {
            throw new IllegalArgumentException("Elias Delta requires positive integer (>= 1), got: " + value);
        }
        int n = 31 - Integer.numberOfLeadingZeros(value); // floor(log2(value))
        String gammaLen = encodeGammaBits(n + 1);
        if (n == 0) {
            return gammaLen;
        }
        StringBuilder sb = new StringBuilder(gammaLen.length() + n);
        sb.append(gammaLen);
        for (int i = n - 1; i >= 0; i--) {
            sb.append(((value >>> i) & 1) == 1 ? '1' : '0');
        }
        return sb.toString();
    }

    /**
     * Encodes an array of positive integers ({@code >= 1}) using Elias Delta coding.
     * Wire format: {@code [4B big-endian count][MSB-first Elias Delta bitstream]}.
     */
    public static byte[] encodeDelta(int[] values) {
        Objects.requireNonNull(values, "values must not be null");
        BitWriter writer = new BitWriter();
        writer.writeInt32(values.length);
        for (int v : values) {
            if (v <= 0) {
                throw new IllegalArgumentException("Elias Delta requires positive integer (>= 1), got: " + v);
            }
            int n = 31 - Integer.numberOfLeadingZeros(v);
            writeGammaValue(writer, n + 1);
            if (n > 0) {
                writer.writeBits(v, n);
            }
        }
        return writer.toByteArray();
    }

    /**
     * Decodes an Elias Delta encoded byte array back into positive integers.
     */
    public static int[] decodeDelta(byte[] encoded) {
        Objects.requireNonNull(encoded, "encoded must not be null");
        if (encoded.length < 4) {
            throw new IllegalArgumentException("Truncated Elias Delta stream: missing 4-byte count header");
        }
        BitReader reader = new BitReader(encoded);
        int count = reader.readInt32();
        if (count < 0) {
            throw new IllegalArgumentException("Negative element count in Elias Delta stream: " + count);
        }
        int[] out = new int[count];
        for (int i = 0; i < count; i++) {
            int len = readGammaValue(reader);
            if (len < 1 || len > 31) {
                throw new IllegalArgumentException("Invalid Elias Delta bit length: " + len);
            }
            int n = len - 1;
            int lower = n == 0 ? 0 : reader.readBits(n);
            out[i] = (1 << n) | lower;
        }
        return out;
    }

    // -------------------------------------------------------------------------
    // Golomb-Rice (M = 2^k, values >= 0)
    // -------------------------------------------------------------------------

    /**
     * Encodes an array of non-negative integers ({@code >= 0}) using Golomb-Rice coding
     * with parameter {@code k} ({@code 0 <= k <= 30}, divisor {@code M = 2^k}).
     * Wire format: {@code [4B big-endian count][1B k][MSB-first Golomb-Rice bitstream]}.
     */
    public static byte[] encodeRice(int[] values, int k) {
        Objects.requireNonNull(values, "values must not be null");
        if (k < 0 || k > 30) {
            throw new IllegalArgumentException("Rice parameter k must be in [0, 30], got: " + k);
        }
        BitWriter writer = new BitWriter();
        writer.writeInt32(values.length);
        writer.writeByte(k);
        int mask = (1 << k) - 1;
        for (int v : values) {
            if (v < 0) {
                throw new IllegalArgumentException("Golomb-Rice requires non-negative integer (>= 0), got: " + v);
            }
            int q = v >>> k;
            if (q > MAX_UNARY_QUOTIENT) {
                throw new IllegalArgumentException("Rice quotient too large for unary encoding (" + q + "); choose larger k");
            }
            writeUnary(writer, q);
            if (k > 0) {
                writer.writeBits(v & mask, k);
            }
        }
        return writer.toByteArray();
    }

    /**
     * Decodes a Golomb-Rice encoded byte array back into non-negative integers.
     */
    public static int[] decodeRice(byte[] encoded) {
        Objects.requireNonNull(encoded, "encoded must not be null");
        if (encoded.length < 5) {
            throw new IllegalArgumentException("Truncated Golomb-Rice stream: missing 5-byte header");
        }
        BitReader reader = new BitReader(encoded);
        int count = reader.readInt32();
        if (count < 0) {
            throw new IllegalArgumentException("Negative element count in Golomb-Rice stream: " + count);
        }
        int k = reader.readByte();
        if (k < 0 || k > 30) {
            throw new IllegalArgumentException("Invalid Rice parameter k in stream header: " + k);
        }
        int[] out = new int[count];
        for (int i = 0; i < count; i++) {
            int q = readUnary(reader);
            int r = k == 0 ? 0 : reader.readBits(k);
            long value = ((long) q << k) | (r & 0xFFFF_FFFFL);
            if (value > Integer.MAX_VALUE) {
                throw new IllegalArgumentException("Decoded Golomb-Rice value overflows signed 32-bit int");
            }
            out[i] = (int) value;
        }
        return out;
    }

    // -------------------------------------------------------------------------
    // General Golomb (arbitrary M >= 1, values >= 0)
    // -------------------------------------------------------------------------

    /**
     * Encodes an array of non-negative integers ({@code >= 0}) using general Golomb coding
     * with divisor {@code m >= 1} and truncated binary remainder encoding.
     * Wire format: {@code [4B big-endian count][4B big-endian m][MSB-first Golomb bitstream]}.
     */
    public static byte[] encodeGolomb(int[] values, int m) {
        Objects.requireNonNull(values, "values must not be null");
        if (m < 1) {
            throw new IllegalArgumentException("Golomb parameter m must be >= 1, got: " + m);
        }
        BitWriter writer = new BitWriter();
        writer.writeInt32(values.length);
        writer.writeInt32(m);
        int b = (m == 1) ? 0 : (32 - Integer.numberOfLeadingZeros(m - 1));
        int cutoff = (b == 0) ? 0 : ((1 << b) - m);
        for (int v : values) {
            if (v < 0) {
                throw new IllegalArgumentException("Golomb requires non-negative integer (>= 0), got: " + v);
            }
            int q = v / m;
            if (q > MAX_UNARY_QUOTIENT) {
                throw new IllegalArgumentException("Golomb quotient too large for unary encoding (" + q + "); choose larger m");
            }
            int r = v % m;
            writeUnary(writer, q);
            if (b > 0) {
                if (r < cutoff) {
                    if (b - 1 > 0) {
                        writer.writeBits(r, b - 1);
                    }
                } else {
                    writer.writeBits(r + cutoff, b);
                }
            }
        }
        return writer.toByteArray();
    }

    /**
     * Decodes a general Golomb encoded byte array back into non-negative integers.
     */
    public static int[] decodeGolomb(byte[] encoded) {
        Objects.requireNonNull(encoded, "encoded must not be null");
        if (encoded.length < 8) {
            throw new IllegalArgumentException("Truncated Golomb stream: missing 8-byte header");
        }
        BitReader reader = new BitReader(encoded);
        int count = reader.readInt32();
        int m = reader.readInt32();
        if (count < 0) {
            throw new IllegalArgumentException("Negative element count in Golomb stream: " + count);
        }
        if (m < 1) {
            throw new IllegalArgumentException("Invalid Golomb parameter m in stream header: " + m);
        }
        int b = (m == 1) ? 0 : (32 - Integer.numberOfLeadingZeros(m - 1));
        int cutoff = (b == 0) ? 0 : ((1 << b) - m);
        int[] out = new int[count];
        for (int i = 0; i < count; i++) {
            int q = readUnary(reader);
            int r;
            if (b == 0) {
                r = 0;
            } else {
                int prefix = (b - 1 == 0) ? 0 : reader.readBits(b - 1);
                if (prefix < cutoff) {
                    r = prefix;
                } else {
                    int extraBit = reader.readBit();
                    r = ((prefix << 1) | extraBit) - cutoff;
                }
            }
            long value = (long) q * m + r;
            if (value > Integer.MAX_VALUE) {
                throw new IllegalArgumentException("Decoded Golomb value overflows signed 32-bit int");
            }
            out[i] = (int) value;
        }
        return out;
    }

    // -------------------------------------------------------------------------
    // Internal bit helpers
    // -------------------------------------------------------------------------

    private static void writeGammaValue(BitWriter writer, int value) {
        int n = 31 - Integer.numberOfLeadingZeros(value);
        for (int i = 0; i < n; i++) {
            writer.writeBit(0);
        }
        writer.writeBits(value, n + 1);
    }

    private static int readGammaValue(BitReader reader) {
        int zeros = 0;
        while (reader.readBit() == 0) {
            zeros++;
            if (zeros > 30) {
                throw new IllegalArgumentException("Elias Gamma prefix exceeds 30 leading zeros (int overflow)");
            }
        }
        if (zeros == 0) {
            return 1;
        }
        int lower = reader.readBits(zeros);
        return (1 << zeros) | lower;
    }

    private static void writeUnary(BitWriter writer, int q) {
        for (int i = 0; i < q; i++) {
            writer.writeBit(1);
        }
        writer.writeBit(0);
    }

    private static int readUnary(BitReader reader) {
        int q = 0;
        while (reader.readBit() == 1) {
            q++;
            if (q > MAX_UNARY_QUOTIENT) {
                throw new IllegalArgumentException("Unary quotient exceeds maximum safe bound");
            }
        }
        return q;
    }

    private static final class BitWriter {
        private final ByteArrayOutputStream out = new ByteArrayOutputStream();
        private int currentByte = 0;
        private int bitsFilled = 0;

        void writeByte(int b) {
            if (bitsFilled != 0) {
                throw new IllegalStateException("Header byte write must be byte-aligned");
            }
            out.write(b & 0xFF);
        }

        void writeInt32(int v) {
            writeByte((v >>> 24) & 0xFF);
            writeByte((v >>> 16) & 0xFF);
            writeByte((v >>> 8) & 0xFF);
            writeByte(v & 0xFF);
        }

        void writeBit(int bit) {
            currentByte = (currentByte << 1) | (bit & 1);
            bitsFilled++;
            if (bitsFilled == 8) {
                out.write(currentByte);
                currentByte = 0;
                bitsFilled = 0;
            }
        }

        void writeBits(int value, int bitCount) {
            for (int i = bitCount - 1; i >= 0; i--) {
                writeBit((value >>> i) & 1);
            }
        }

        byte[] toByteArray() {
            if (bitsFilled > 0) {
                out.write(currentByte << (8 - bitsFilled));
                currentByte = 0;
                bitsFilled = 0;
            }
            return out.toByteArray();
        }
    }

    private static final class BitReader {
        private final byte[] data;
        private int bytePos = 0;
        private int bitPos = 0; // 0..7 within current byte, MSB-first

        BitReader(byte[] data) {
            this.data = data;
        }

        int readByte() {
            if (bitPos != 0 || bytePos >= data.length) {
                throw new IllegalArgumentException("Unexpected end of stream reading header byte");
            }
            return data[bytePos++] & 0xFF;
        }

        int readInt32() {
            int b0 = readByte();
            int b1 = readByte();
            int b2 = readByte();
            int b3 = readByte();
            return (b0 << 24) | (b1 << 16) | (b2 << 8) | b3;
        }

        int readBit() {
            if (bytePos >= data.length) {
                throw new IllegalArgumentException("Unexpected end of bitstream");
            }
            int bit = (data[bytePos] >>> (7 - bitPos)) & 1;
            bitPos++;
            if (bitPos == 8) {
                bitPos = 0;
                bytePos++;
            }
            return bit;
        }

        int readBits(int bitCount) {
            int result = 0;
            for (int i = 0; i < bitCount; i++) {
                result = (result << 1) | readBit();
            }
            return result;
        }
    }
}
