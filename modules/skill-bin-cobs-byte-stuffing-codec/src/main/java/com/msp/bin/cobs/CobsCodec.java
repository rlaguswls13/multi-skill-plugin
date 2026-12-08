package com.msp.bin.cobs;

import java.util.Arrays;
import java.util.Objects;

/**
 * Pure Java 21 Consistent Overhead Byte Stuffing (COBS) encoder and decoder
 * (Cheshire &amp; Baker, 1999).
 *
 * <p>Guarantees that encoded payloads contain zero {@code 0x00} bytes, allowing {@code 0x00}
 * to be used unambiguously as a packet delimiter on serial, UART, and TCP byte streams,
 * with a predictable overhead of at most 1 byte per 254 input bytes.</p>
 */
public final class CobsCodec {

    private CobsCodec() {
    }

    /**
     * Returns the maximum encoded length (without trailing delimiter) for a payload of {@code inputLength} bytes.
     */
    public static int maxEncodedLength(int inputLength) {
        if (inputLength < 0) {
            throw new IllegalArgumentException("inputLength must be >= 0, got: " + inputLength);
        }
        return inputLength + (inputLength / 254) + 1;
    }

    /**
     * Encodes arbitrary bytes using COBS. The returned array never contains {@code 0x00}.
     *
     * @param src raw payload bytes
     * @return COBS-encoded bytes (at least 1 byte; empty input encodes to {@code {0x01}})
     */
    public static byte[] encode(byte[] src) {
        Objects.requireNonNull(src, "src must not be null");
        if (src.length == 0) {
            return new byte[]{0x01};
        }

        byte[] out = new byte[maxEncodedLength(src.length)];
        int codeIndex = 0;
        int writeIndex = 1;
        int code = 1;

        for (int i = 0; i < src.length; i++) {
            byte b = src[i];
            if (b == 0) {
                out[codeIndex] = (byte) code;
                codeIndex = writeIndex++;
                code = 1;
            } else {
                out[writeIndex++] = b;
                code++;
                if (code == 0xFF) {
                    out[codeIndex] = (byte) 0xFF;
                    if (i + 1 < src.length) {
                        codeIndex = writeIndex++;
                        code = 1;
                    } else {
                        code = 0;
                    }
                }
            }
        }

        if (code != 0) {
            out[codeIndex] = (byte) code;
        }
        return Arrays.copyOf(out, writeIndex);
    }

    /**
     * Decodes a COBS-encoded byte array back into the original payload.
     *
     * @param encoded COBS-encoded bytes (must not contain {@code 0x00})
     * @return decoded original payload
     * @throws IllegalArgumentException if {@code encoded} is empty, contains {@code 0x00}, or is truncated
     */
    public static byte[] decode(byte[] encoded) {
        Objects.requireNonNull(encoded, "encoded must not be null");
        if (encoded.length == 0) {
            throw new IllegalArgumentException("COBS encoded data must not be empty");
        }

        byte[] out = new byte[encoded.length];
        int readIndex = 0;
        int writeIndex = 0;

        while (readIndex < encoded.length) {
            int code = encoded[readIndex++] & 0xFF;
            if (code == 0) {
                throw new IllegalArgumentException(
                        "Unexpected 0x00 byte in COBS payload at offset " + (readIndex - 1));
            }

            int copyCount = code - 1;
            if (readIndex + copyCount > encoded.length) {
                throw new IllegalArgumentException(
                        "Truncated COBS block at offset " + (readIndex - 1)
                                + ": code=" + code + ", remaining=" + (encoded.length - readIndex));
            }

            for (int i = 0; i < copyCount; i++) {
                byte b = encoded[readIndex++];
                if (b == 0) {
                    throw new IllegalArgumentException(
                            "Unexpected 0x00 data byte inside COBS block at offset " + (readIndex - 1));
                }
                out[writeIndex++] = b;
            }

            if (code < 0xFF && readIndex < encoded.length) {
                out[writeIndex++] = 0x00;
            }
        }

        return Arrays.copyOf(out, writeIndex);
    }

    /**
     * Encodes {@code src} with COBS and appends a trailing {@code 0x00} frame delimiter.
     */
    public static byte[] encodeFrame(byte[] src) {
        byte[] encoded = encode(src);
        byte[] frame = Arrays.copyOf(encoded, encoded.length + 1);
        frame[encoded.length] = 0x00;
        return frame;
    }

    /**
     * Decodes a COBS frame terminated by a trailing {@code 0x00} delimiter.
     */
    public static byte[] decodeFrame(byte[] frame) {
        Objects.requireNonNull(frame, "frame must not be null");
        if (frame.length < 2) {
            throw new IllegalArgumentException("COBS frame must be at least 2 bytes, got: " + frame.length);
        }
        if (frame[frame.length - 1] != 0x00) {
            throw new IllegalArgumentException("COBS frame must end with 0x00 delimiter");
        }
        return decode(Arrays.copyOf(frame, frame.length - 1));
    }
}
