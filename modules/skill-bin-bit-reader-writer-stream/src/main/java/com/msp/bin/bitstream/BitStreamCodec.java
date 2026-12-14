package com.msp.bin.bitstream;

import java.io.ByteArrayOutputStream;
import java.util.Objects;

/**
 * Pure Java 21 MSB-first arbitrary bit-width (1..64 bits) stream writer and reader
 * for compact binary headers, Huffman codes, and telemetry bit-packing.
 */
public final class BitStreamCodec {

    private BitStreamCodec() {}

    public static final class BitWriter {
        private final ByteArrayOutputStream out = new ByteArrayOutputStream();
        private int currentByte;
        private int bitsFilled;

        public void writeBits(long value, int bitCount) {
            if (bitCount < 1 || bitCount > 64) {
                throw new IllegalArgumentException("bitCount must be 1..64, got " + bitCount);
            }
            for (int i = bitCount - 1; i >= 0; i--) {
                int bit = (int) ((value >>> i) & 1L);
                currentByte = (currentByte << 1) | bit;
                bitsFilled++;
                if (bitsFilled == 8) {
                    out.write(currentByte);
                    currentByte = 0;
                    bitsFilled = 0;
                }
            }
        }

        public byte[] toByteArray() {
            byte[] full = out.toByteArray();
            if (bitsFilled == 0) return full;
            byte[] padded = new byte[full.length + 1];
            System.arraycopy(full, 0, padded, 0, full.length);
            padded[full.length] = (byte) (currentByte << (8 - bitsFilled));
            return padded;
        }
    }

    public static final class BitReader {
        private final byte[] data;
        private int bitPos;

        public BitReader(byte[] data) {
            this.data = Objects.requireNonNull(data, "data").clone();
        }

        public long readBits(int bitCount) {
            if (bitCount < 1 || bitCount > 64) {
                throw new IllegalArgumentException("bitCount must be 1..64, got " + bitCount);
            }
            if (bitPos + bitCount > data.length * 8) {
                throw new IllegalArgumentException("Not enough bits remaining");
            }
            long result = 0;
            for (int i = 0; i < bitCount; i++) {
                int byteIdx = bitPos >>> 3;
                int bitOffset = 7 - (bitPos & 7);
                int bit = (data[byteIdx] >>> bitOffset) & 1;
                result = (result << 1) | bit;
                bitPos++;
            }
            return result;
        }

        public int remainingBits() {
            return data.length * 8 - bitPos;
        }
    }
}
