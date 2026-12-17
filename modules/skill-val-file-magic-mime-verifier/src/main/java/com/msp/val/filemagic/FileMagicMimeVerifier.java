package com.msp.val.filemagic;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Optional;

/**
 * Pure Java binary magic-bytes file type detector and declared MIME verifier.
 * Detects PNG, JPEG, GIF, WEBP, PDF, ZIP, and GZIP from header bytes without trusting file extensions.
 */
public final class FileMagicMimeVerifier {

    public record DetectedType(String mimeType, String extension) {}

    private FileMagicMimeVerifier() {
    }

    public static Optional<DetectedType> detect(byte[] header) {
        if (header == null || header.length < 2) return Optional.empty();
        if (startsWith(header, 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)) {
            return Optional.of(new DetectedType("image/png", "png"));
        }
        if (startsWith(header, 0xFF, 0xD8, 0xFF)) {
            return Optional.of(new DetectedType("image/jpeg", "jpg"));
        }
        if (startsWithAscii(header, "GIF87a") || startsWithAscii(header, "GIF89a")) {
            return Optional.of(new DetectedType("image/gif", "gif"));
        }
        if (header.length >= 12 && startsWithAscii(header, "RIFF")
                && header[8] == 'W' && header[9] == 'E' && header[10] == 'B' && header[11] == 'P') {
            return Optional.of(new DetectedType("image/webp", "webp"));
        }
        if (startsWithAscii(header, "%PDF-")) {
            return Optional.of(new DetectedType("application/pdf", "pdf"));
        }
        if (startsWith(header, 0x50, 0x4B, 0x03, 0x04) || startsWith(header, 0x50, 0x4B, 0x05, 0x06)) {
            return Optional.of(new DetectedType("application/zip", "zip"));
        }
        if (startsWith(header, 0x1F, 0x8B)) {
            return Optional.of(new DetectedType("application/gzip", "gz"));
        }
        return Optional.empty();
    }

    public static boolean matchesDeclaredMime(byte[] header, String declaredMime) {
        if (declaredMime == null || declaredMime.isBlank()) return false;
        String norm = declaredMime.trim().toLowerCase(Locale.ROOT);
        int semi = norm.indexOf(';');
        if (semi >= 0) norm = norm.substring(0, semi).trim();
        Optional<DetectedType> detected = detect(header);
        return detected.isPresent() && detected.get().mimeType().equals(norm);
    }

    private static boolean startsWith(byte[] data, int... sig) {
        if (data.length < sig.length) return false;
        for (int i = 0; i < sig.length; i++) {
            if ((data[i] & 0xFF) != sig[i]) return false;
        }
        return true;
    }

    private static boolean startsWithAscii(byte[] data, String prefix) {
        byte[] sig = prefix.getBytes(StandardCharsets.US_ASCII);
        if (data.length < sig.length) return false;
        for (int i = 0; i < sig.length; i++) {
            if (data[i] != sig[i]) return false;
        }
        return true;
    }
}
