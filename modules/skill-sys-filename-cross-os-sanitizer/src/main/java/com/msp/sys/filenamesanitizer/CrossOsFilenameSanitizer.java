package com.msp.sys.filenamesanitizer;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Set;

/**
 * Cross-OS (Windows / Linux / macOS) filename sanitizer preventing reserved device names,
 * illegal characters, trailing dots/spaces, path traversal, and >255 UTF-8 byte overflows (Pure Java 21).
 */
public final class CrossOsFilenameSanitizer {

    private static final Set<String> WINDOWS_RESERVED = Set.of(
            "CON", "PRN", "AUX", "NUL",
            "COM1", "COM2", "COM3", "COM4", "COM5", "COM6", "COM7", "COM8", "COM9",
            "LPT1", "LPT2", "LPT3", "LPT4", "LPT5", "LPT6", "LPT7", "LPT8", "LPT9"
    );

    private CrossOsFilenameSanitizer() {
    }

    public static String sanitize(String rawFilename) {
        return sanitize(rawFilename, "_", 255);
    }

    public static String sanitize(String rawFilename, String replacement, int maxUtf8Bytes) {
        if (maxUtf8Bytes < 16) throw new IllegalArgumentException("maxUtf8Bytes must be >= 16");
        if (rawFilename == null || rawFilename.isBlank()) {
            return "unnamed";
        }
        String rep = replacement == null ? "_" : replacement;
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < rawFilename.length(); i++) {
            char c = rawFilename.charAt(i);
            if (c < 0x20 || c == 0x7F || "<>:\"/\\|?*".indexOf(c) >= 0) {
                sb.append(rep);
            } else {
                sb.append(c);
            }
        }
        String cleaned = sb.toString().trim();
        while (cleaned.endsWith(".") || cleaned.endsWith(" ")) {
            cleaned = cleaned.substring(0, cleaned.length() - 1);
        }
        while (cleaned.startsWith(".") || cleaned.startsWith(" ")) {
            cleaned = cleaned.substring(1);
        }
        cleaned = cleaned.replace("..", rep);
        if (cleaned.isEmpty()) {
            cleaned = "unnamed";
        }

        int dot = cleaned.indexOf('.');
        String stem = dot >= 0 ? cleaned.substring(0, dot) : cleaned;
        if (WINDOWS_RESERVED.contains(stem.toUpperCase(Locale.ROOT))) {
            cleaned = "_" + cleaned;
        }

        return truncateUtf8PreservingExtension(cleaned, maxUtf8Bytes);
    }

    private static String truncateUtf8PreservingExtension(String name, int maxBytes) {
        if (name.getBytes(StandardCharsets.UTF_8).length <= maxBytes) {
            return name;
        }
        int lastDot = name.lastIndexOf('.');
        String ext = (lastDot > 0 && name.length() - lastDot <= 16) ? name.substring(lastDot) : "";
        String base = ext.isEmpty() ? name : name.substring(0, lastDot);
        int extBytes = ext.getBytes(StandardCharsets.UTF_8).length;
        int budget = Math.max(1, maxBytes - extBytes);

        StringBuilder out = new StringBuilder();
        int used = 0;
        for (int i = 0; i < base.length(); ) {
            int cp = base.codePointAt(i);
            String ch = new String(Character.toChars(cp));
            int b = ch.getBytes(StandardCharsets.UTF_8).length;
            if (used + b > budget) break;
            out.append(ch);
            used += b;
            i += Character.charCount(cp);
        }
        return out.append(ext).toString();
    }
}
