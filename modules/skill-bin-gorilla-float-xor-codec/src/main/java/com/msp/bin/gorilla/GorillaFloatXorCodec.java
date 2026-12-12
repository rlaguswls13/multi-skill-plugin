package com.msp.bin.gorilla;

import java.io.ByteArrayOutputStream;
import java.util.Objects;

/**
 * Pure Java 21 Facebook Gorilla (Pelkonen et al., VLDB 2015) time-series {@code double[]}
 * XOR bit-stream compressor and decompressor.
 * <p>
 * Exploits high similarity between consecutive IEEE-754 floating-point samples by XOR-ing
 * adjacent 64-bit values and reusing the previous leading/trailing zero window whenever possible.
 * Preserves exact IEEE-754 bit patterns including {@code -0.0}, {@code ±Infinity}, and {@code NaN}.
 */
public final class GorillaFloatXorCodec {

    private static final int UNINITIALIZED_LEADING = Integer.MAX_VALUE;

    private GorillaFloatXorCodec() {
    }

    /**
     * Compresses a {@code double[]} time series into a compact Gorilla XOR bit-stream
     * prefixed with a 4-byte big-endian element count.
     *
     * @param values input floating-point series
     * @return Gorilla-compressed bytes
     */
    public static byte[] compress(double[] values) {
        Objects.requireNonNull(values, "values must not be null");
        int count = values.length;
        if (count == 0) {
            return new byte[]{0, 0, 0, 0};
        }

        BitWriter writer = new BitWriter(Math.max(16, count * 2 + 12));
        // 4-byte big-endian count header
        writer.writeBits(count & 0xFFFFFFFFL, 32);

        long prevVal = Double.doubleToRawLongBits(values[0]);
        writer.writeBits(prevVal, 64);

        int prevLeading = UNINITIALIZED_LEADING;
        int prevTrailing = 0;

        for (int i = 1; i < count; i++) {
            long curVal = Double.doubleToRawLongBits(values[i]);
            long xor = curVal ^ prevVal;

            if (xor == 0L) {
                // Control bit '0': value identical to previous
                writer.writeBit(0);
            } else {
                // Control bit '1': non-zero XOR
                writer.writeBit(1);

                int leading = Math.min(Long.numberOfLeadingZeros(xor), 31);
                int trailing = Long.numberOfTrailingZeros(xor);

                if (prevLeading != UNINITIALIZED_LEADING
                        && leading >= prevLeading
                        && trailing >= prevTrailing) {
                    // Control bit '0': reuse previous leading/trailing zero window
                    writer.writeBit(0);
                    int sigBits = 64 - prevLeading - prevTrailing;
                    writer.writeBits(xor >>> prevTrailing, sigBits);
                } else {
                    // Control bit '1': emit new 5-bit leading + 6-bit (sigBits - 1) + meaningful bits
                    writer.writeBit(1);
                    int sigBits = 64 - leading - trailing; // 1..64
                    writer.writeBits(leading, 5);
                    writer.writeBits(sigBits - 1, 6);
                    writer.writeBits(xor >>> trailing, sigBits);
                    prevLeading = leading;
                    prevTrailing = trailing;
                }
            }
            prevVal = curVal;
        }

        return writer.toByteArray();
    }

    /**
     * Decompresses a Gorilla XOR bit-stream produced by {@link #compress(double[])}.
     *
     * @param compressed Gorilla-compressed bytes
     * @return restored {@code double[]} array with bit-identical IEEE-754 values
     */
    public static double[] decompress(byte[] compressed) {
        Objects.requireNonNull(compressed, "compressed must not be null");
        if (compressed.length < 4) {
            throw new IllegalArgumentException("Truncated Gorilla header: expected at least 4 bytes");
        }

        BitReader reader = new BitReader(compressed);
        int count = (int) reader.readBits(32);
        if (count < 0) {
            throw new IllegalArgumentException("Invalid negative Gorilla sample count: " + count);
        }
        if (count == 0) {
            if (compressed.length != 4) {
                throw new IllegalArgumentException("Unexpected trailing bytes for empty Gorilla stream");
            }
            return new double[0];
        }

        double[] result = new double[count];
        long prevVal = reader.readBits(64);
        result[0] = Double.longBitsToDouble(prevVal);

        int prevLeading = UNINITIALIZED_LEADING;
        int prevTrailing = 0;

        for (int i = 1; i < count; i++) {
            int nonZero = reader.readBit();
            if (nonZero == 0) {
                result[i] = Double.longBitsToDouble(prevVal);
                continue;
            }

            int newWindow = reader.readBit();
            if (newWindow == 0) {
                if (prevLeading == UNINITIALIZED_LEADING) {
                    throw new IllegalArgumentException(
                            "Corrupted Gorilla stream: window reuse before initial window at index " + i);
                }
            } else {
                prevLeading = (int) reader.readBits(5);
                int sigBits = (int) reader.readBits(6) + 1;
                prevTrailing = 64 - prevLeading - sigBits;
                if (prevTrailing < 0) {
                    throw new IllegalArgumentException(
                            "Corrupted Gorilla window: leading=" + prevLeading + ", sigBits=" + sigBits);
                }
            }

            int sigBits = 64 - prevLeading - prevTrailing;
            long meaningful = reader.readBits(sigBits);
            prevVal = prevVal ^ (meaningful << prevTrailing);
            result[i] = Double.longBitsToDouble(prevVal);
        }

        return result;
    }

    private static final class BitWriter {
        private final ByteArrayOutputStream out;
        private int currentByte;
        private int bitCount;

        BitWriter(int initialCapacity) {
            this.out = new ByteArrayOutputStream(initialCapacity);
        }

        void writeBit(int bit) {
            currentByte = (currentByte << 1) | (bit & 1);
            bitCount++;
            if (bitCount == 8) {
                out.write(currentByte);
                currentByte = 0;
                bitCount = 0;
            }
        }

        void writeBits(long value, int numBits) {
            for (int i = numBits - 1; i >= 0; i--) {
                writeBit((int) ((value >>> i) & 1L));
            }
        }

        byte[] toByteArray() {
            if (bitCount > 0) {
                out.write(currentByte << (8 - bitCount));
                currentByte = 0;
                bitCount = 0;
            }
            return out.toByteArray();
        }
    }

    private static final class BitReader {
        private final byte[] data;
        private int bytePos;
        private int bitPos; // 0..7 MSB-first

        BitReader(byte[] data) {
            this.data = data;
        }

        int readBit() {
            if (bytePos >= data.length) {
                throw new IllegalArgumentException("Unexpected end of Gorilla bit-stream");
            }
            int bit = (data[bytePos] >>> (7 - bitPos)) & 1;
            bitPos++;
            if (bitPos == 8) {
                bitPos = 0;
                bytePos++;
            }
            return bit;
        }

        long readBits(int numBits) {
            long val = 0L;
            for (int i = 0; i < numBits; i++) {
                val = (val << 1) | readBit();
            }
            return val;
        }
    }
}
