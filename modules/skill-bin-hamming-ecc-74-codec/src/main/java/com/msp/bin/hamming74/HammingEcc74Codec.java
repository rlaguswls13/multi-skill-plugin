package com.msp.bin.hamming74;

/**
 * Hamming(7,4) and Extended Hamming(8,4) SECDED (Single-Error-Correcting, Double-Error-Detecting)
 * binary error correction codec for nibbles and byte arrays.
 */
public final class HammingEcc74Codec {

    public record DecodeResult(int nibble, boolean corrected, boolean doubleErrorDetected, int errorBitPosition) {}

    private HammingEcc74Codec() {}

    public static int encode74(int nibble) {
        int d1 = (nibble >>> 3) & 1;
        int d2 = (nibble >>> 2) & 1;
        int d3 = (nibble >>> 1) & 1;
        int d4 = nibble & 1;
        int p1 = d1 ^ d2 ^ d4;
        int p2 = d1 ^ d3 ^ d4;
        int p3 = d2 ^ d3 ^ d4;
        // bit positions 1..7 -> MSB..LSB: p1 p2 d1 p3 d2 d3 d4
        return (p1 << 6) | (p2 << 5) | (d1 << 4) | (p3 << 3) | (d2 << 2) | (d3 << 1) | d4;
    }

    public static DecodeResult decode74(int code7) {
        int c = code7 & 0x7F;
        int p1 = (c >>> 6) & 1;
        int p2 = (c >>> 5) & 1;
        int d1 = (c >>> 4) & 1;
        int p3 = (c >>> 3) & 1;
        int d2 = (c >>> 2) & 1;
        int d3 = (c >>> 1) & 1;
        int d4 = c & 1;

        int s1 = p1 ^ d1 ^ d2 ^ d4;
        int s2 = p2 ^ d1 ^ d3 ^ d4;
        int s3 = p3 ^ d2 ^ d3 ^ d4;
        int syndrome = s1 | (s2 << 1) | (s3 << 2);

        boolean corrected = false;
        if (syndrome != 0) {
            int bitMask = 1 << (7 - syndrome);
            c ^= bitMask;
            corrected = true;
        }
        int rd1 = (c >>> 4) & 1;
        int rd2 = (c >>> 2) & 1;
        int rd3 = (c >>> 1) & 1;
        int rd4 = c & 1;
        int nibble = (rd1 << 3) | (rd2 << 2) | (rd3 << 1) | rd4;
        return new DecodeResult(nibble, corrected, false, syndrome);
    }

    public static int encodeSecded84(int nibble) {
        int c7 = encode74(nibble);
        int overallParity = Integer.bitCount(c7) & 1;
        return (c7 << 1) | overallParity;
    }

    public static DecodeResult decodeSecded84(int code8) {
        int c8 = code8 & 0xFF;
        int overallParity = Integer.bitCount(c8) & 1;
        int c7 = c8 >>> 1;
        DecodeResult r7 = decode74(c7);
        if (r7.errorBitPosition() != 0 && overallParity == 0) {
            return new DecodeResult(r7.nibble(), false, true, r7.errorBitPosition());
        }
        if (r7.errorBitPosition() == 0 && overallParity == 1) {
            return new DecodeResult(r7.nibble(), true, false, 8);
        }
        return r7;
    }

    public static byte[] encodeBytesSecded(byte[] input) {
        byte[] out = new byte[input.length * 2];
        for (int i = 0; i < input.length; i++) {
            int b = input[i] & 0xFF;
            out[2 * i] = (byte) encodeSecded84(b >>> 4);
            out[2 * i + 1] = (byte) encodeSecded84(b & 0x0F);
        }
        return out;
    }

    public static byte[] decodeBytesSecded(byte[] encoded) {
        if (encoded.length % 2 != 0) {
            throw new IllegalArgumentException("Encoded SECDED length must be even");
        }
        byte[] out = new byte[encoded.length / 2];
        for (int i = 0; i < out.length; i++) {
            DecodeResult hi = decodeSecded84(encoded[2 * i] & 0xFF);
            DecodeResult lo = decodeSecded84(encoded[2 * i + 1] & 0xFF);
            if (hi.doubleErrorDetected() || lo.doubleErrorDetected()) {
                throw new IllegalArgumentException("Uncorrectable double-bit error detected at byte " + i);
            }
            out[i] = (byte) ((hi.nibble() << 4) | lo.nibble());
        }
        return out;
    }
}
