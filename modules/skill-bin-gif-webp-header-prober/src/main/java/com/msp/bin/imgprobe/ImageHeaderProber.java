package com.msp.bin.imgprobe;

import java.nio.charset.StandardCharsets;
import java.util.Objects;

/**
 * Magic-byte format & dimension prober for GIF, WebP (VP8X/VP8L), BMP, and ICO headers.
 */
public final class ImageHeaderProber {

    public enum Format { GIF, WEBP, BMP, ICO }

    public record ImageHeader(Format format, int width, int height) {
    }

    private ImageHeaderProber() {
    }

    public static ImageHeader probe(byte[] data) {
        Objects.requireNonNull(data, "data must not be null");
        if (data.length >= 10 && startsWithAscii(data, 0, "GIF8")) {
            int w = le16(data, 6);
            int h = le16(data, 8);
            return new ImageHeader(Format.GIF, w, h);
        }
        if (data.length >= 26 && data[0] == 'B' && data[1] == 'M') {
            int w = le32(data, 18);
            int h = Math.abs(le32(data, 22));
            return new ImageHeader(Format.BMP, w, h);
        }
        if (data.length >= 8 && data[0] == 0 && data[1] == 0 && data[2] == 1 && data[3] == 0) {
            int w = data[6] & 0xFF;
            int h = data[7] & 0xFF;
            return new ImageHeader(Format.ICO, w == 0 ? 256 : w, h == 0 ? 256 : h);
        }
        if (data.length >= 30 && startsWithAscii(data, 0, "RIFF") && startsWithAscii(data, 8, "WEBP")) {
            if (startsWithAscii(data, 12, "VP8X")) {
                int w = 1 + ((data[24] & 0xFF) | ((data[25] & 0xFF) << 8) | ((data[26] & 0xFF) << 16));
                int h = 1 + ((data[27] & 0xFF) | ((data[28] & 0xFF) << 8) | ((data[29] & 0xFF) << 16));
                return new ImageHeader(Format.WEBP, w, h);
            }
            if (startsWithAscii(data, 12, "VP8L") && data.length >= 25) {
                int bits = le32(data, 21);
                int w = (bits & 0x3FFF) + 1;
                int h = ((bits >> 14) & 0x3FFF) + 1;
                return new ImageHeader(Format.WEBP, w, h);
            }
        }
        throw new IllegalArgumentException("Unsupported or truncated image header");
    }

    private static boolean startsWithAscii(byte[] data, int offset, String ascii) {
        byte[] target = ascii.getBytes(StandardCharsets.US_ASCII);
        if (data.length < offset + target.length) return false;
        for (int i = 0; i < target.length; i++) {
            if (data[offset + i] != target[i]) return false;
        }
        return true;
    }

    private static int le16(byte[] b, int o) {
        return (b[o] & 0xFF) | ((b[o + 1] & 0xFF) << 8);
    }

    private static int le32(byte[] b, int o) {
        return (b[o] & 0xFF) | ((b[o + 1] & 0xFF) << 8) | ((b[o + 2] & 0xFF) << 16) | ((b[o + 3] & 0xFF) << 24);
    }
}
