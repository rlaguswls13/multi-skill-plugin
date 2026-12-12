package com.msp.bin.packbits;

import java.io.ByteArrayOutputStream;
import java.util.Objects;

/**
 * Pure Java 21 Apple / TIFF 6.0 PackBits Run-Length Encoding (RLE) compressor and decompressor.
 * <p>
 * Control byte {@code n} (signed 8-bit):
 * <ul>
 *   <li>{@code 0..127}: copy the next {@code n + 1} bytes literally ({@code 1..128} bytes)</li>
 *   <li>{@code -127..-1}: repeat the next single byte {@code 1 - n} times ({@code 2..128} times)</li>
 *   <li>{@code -128} ({@code 0x80}): no-op (skipped during decompression)</li>
 * </ul>
 */
public final class PackBitsCodec {

    private static final int MAX_RUN_LENGTH = 128;

    private PackBitsCodec() {
    }

    /**
     * Compresses {@code src} using Apple/TIFF PackBits run-length encoding.
     *
     * @param src uncompressed bytes
     * @return PackBits-compressed byte array
     */
    public static byte[] compress(byte[] src) {
        Objects.requireNonNull(src, "src must not be null");
        int len = src.length;
        if (len == 0) {
            return new byte[0];
        }

        ByteArrayOutputStream out = new ByteArrayOutputStream(len + (len / 128) + 2);
        int i = 0;

        while (i < len) {
            // Check if a repeat run starts at i
            int runLen = countRepeatRun(src, i, len);
            if (runLen >= 2) {
                int chunk = Math.min(runLen, MAX_RUN_LENGTH);
                out.write((byte) (1 - chunk)); // -1..-127
                out.write(src[i] & 0xFF);
                i += chunk;
            } else {
                // Accumulate literal run up to 128 bytes, stopping before any repeat run of >= 3 bytes
                // (or >= 2 bytes at the end of a chunk)
                int litStart = i;
                int litLen = 0;
                while (i < len && litLen < MAX_RUN_LENGTH) {
                    int nextRun = countRepeatRun(src, i, len);
                    if (nextRun >= 3 || (nextRun == 2 && litLen == 0)) {
                        break;
                    }
                    i++;
                    litLen++;
                }
                out.write((byte) (litLen - 1)); // 0..127
                out.write(src, litStart, litLen);
            }
        }

        return out.toByteArray();
    }

    /**
     * Decompresses a PackBits-encoded byte array, honoring {@code -128} no-op control bytes.
     *
     * @param encoded PackBits-encoded bytes
     * @return restored uncompressed byte array
     */
    public static byte[] decompress(byte[] encoded) {
        Objects.requireNonNull(encoded, "encoded must not be null");
        if (encoded.length == 0) {
            return new byte[0];
        }

        ByteArrayOutputStream out = new ByteArrayOutputStream(encoded.length * 2);
        int i = 0;
        int len = encoded.length;

        while (i < len) {
            int header = encoded[i++]; // signed -128..127
            if (header == -128) {
                // No-op per Apple/TIFF PackBits specification
                continue;
            }
            if (header >= 0) {
                int count = header + 1;
                if (i + count > len) {
                    throw new IllegalArgumentException(
                            "Truncated PackBits literal run: expected " + count + " bytes, remaining " + (len - i));
                }
                out.write(encoded, i, count);
                i += count;
            } else {
                int count = 1 - header; // 2..128
                if (i >= len) {
                    throw new IllegalArgumentException("Truncated PackBits repeat run: missing repeated byte");
                }
                byte value = encoded[i++];
                for (int k = 0; k < count; k++) {
                    out.write(value & 0xFF);
                }
            }
        }

        return out.toByteArray();
    }

    private static int countRepeatRun(byte[] src, int start, int len) {
        byte first = src[start];
        int count = 1;
        int limit = Math.min(len - start, MAX_RUN_LENGTH);
        while (count < limit && src[start + count] == first) {
            count++;
        }
        return count;
    }
}
