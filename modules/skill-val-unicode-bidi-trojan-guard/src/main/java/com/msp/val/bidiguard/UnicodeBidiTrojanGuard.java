package com.msp.val.bidiguard;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Pure Java 21 Trojan Source (CVE-2021-42574) Unicode BiDi control character detector and stripper.
 */
public final class UnicodeBidiTrojanGuard {

    public record Finding(int index, int codePoint, String unicodeHex) {
    }

    public record ScanResult(boolean safe, List<Finding> findings) {
    }

    private UnicodeBidiTrojanGuard() {
    }

    public static boolean isBidiControl(int codePoint) {
        return (codePoint >= 0x202A && codePoint <= 0x202E)
                || (codePoint >= 0x2066 && codePoint <= 0x2069)
                || codePoint == 0x200E
                || codePoint == 0x200F
                || codePoint == 0x061C;
    }

    public static ScanResult scan(String text) {
        Objects.requireNonNull(text, "text must not be null");
        List<Finding> findings = new ArrayList<>();
        for (int i = 0; i < text.length(); ) {
            int cp = text.codePointAt(i);
            if (isBidiControl(cp)) {
                findings.add(new Finding(i, cp, String.format("U+%04X", cp)));
            }
            i += Character.charCount(cp);
        }
        return new ScanResult(findings.isEmpty(), List.copyOf(findings));
    }

    public static String stripBidiControls(String text) {
        Objects.requireNonNull(text, "text must not be null");
        StringBuilder sb = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); ) {
            int cp = text.codePointAt(i);
            if (!isBidiControl(cp)) {
                sb.appendCodePoint(cp);
            }
            i += Character.charCount(cp);
        }
        return sb.toString();
    }
}
