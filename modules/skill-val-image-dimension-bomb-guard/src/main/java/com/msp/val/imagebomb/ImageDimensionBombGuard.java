package com.msp.val.imagebomb;

import java.util.Optional;

/**
 * Pure Java header-only image dimension extractor &amp; decompression-bomb guard.
 * Reads width/height directly from PNG IHDR, GIF Logical Screen Descriptor, or BMP DIB header
 * without decoding pixel buffers into heap memory.
 */
public final class ImageDimensionBombGuard {

    public record Dimensions(String format, int width, int height) {
        public long totalPixels() {
            return (long) width * (long) height;
        }
    }

    public record GuardDecision(boolean safe, Dimensions dimensions, String reason) {}

    private ImageDimensionBombGuard() {
    }

    public static Optional<Dimensions> readDimensions(byte[] header) {
        if (header == null) return Optional.empty();
        // PNG: 8-byte sig + 4-byte length + "IHDR" + 4-byte width + 4-byte height (24 bytes)
        if (header.length >= 24 && (header[0] & 0xFF) == 0x89 && header[1] == 'P' && header[2] == 'N' && header[3] == 'G'
                && header[12] == 'I' && header[13] == 'H' && header[14] == 'D' && header[15] == 'R') {
            int w = readBeInt(header, 16);
            int h = readBeInt(header, 20);
            return Optional.of(new Dimensions("PNG", w, h));
        }
        // GIF87a / GIF89a: 6-byte sig + 2-byte LE width + 2-byte LE height
        if (header.length >= 10 && header[0] == 'G' && header[1] == 'I' && header[2] == 'F') {
            int w = (header[6] & 0xFF) | ((header[7] & 0xFF) << 8);
            int h = (header[8] & 0xFF) | ((header[9] & 0xFF) << 8);
            return Optional.of(new Dimensions("GIF", w, h));
        }
        // BMP: "BM" + 16 bytes + 4-byte LE width + 4-byte LE height
        if (header.length >= 26 && header[0] == 'B' && header[1] == 'M') {
            int w = readLeInt(header, 18);
            int h = Math.abs(readLeInt(header, 22));
            return Optional.of(new Dimensions("BMP", w, h));
        }
        return Optional.empty();
    }

    public static GuardDecision evaluate(byte[] header, int maxWidth, int maxHeight, long maxTotalPixels) {
        Optional<Dimensions> opt = readDimensions(header);
        if (opt.isEmpty()) {
            return new GuardDecision(false, null, "Unrecognized or truncated image header");
        }
        Dimensions d = opt.get();
        if (d.width() <= 0 || d.height() <= 0) {
            return new GuardDecision(false, d, "Invalid non-positive dimensions");
        }
        if (d.width() > maxWidth || d.height() > maxHeight) {
            return new GuardDecision(false, d, "Dimension exceeds limit: " + d.width() + "x" + d.height());
        }
        if (d.totalPixels() > maxTotalPixels) {
            return new GuardDecision(false, d, "Total pixels exceed limit: " + d.totalPixels());
        }
        return new GuardDecision(true, d, "OK");
    }

    private static int readBeInt(byte[] b, int off) {
        return ((b[off] & 0xFF) << 24) | ((b[off + 1] & 0xFF) << 16)
                | ((b[off + 2] & 0xFF) << 8) | (b[off + 3] & 0xFF);
    }

    private static int readLeInt(byte[] b, int off) {
        return (b[off] & 0xFF) | ((b[off + 1] & 0xFF) << 8)
                | ((b[off + 2] & 0xFF) << 16) | ((b[off + 3] & 0xFF) << 24);
    }
}
