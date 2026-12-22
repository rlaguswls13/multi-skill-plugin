package com.msp.text.piiredactor;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Unified PII scanner and redactor detecting email addresses, Korean mobile phone numbers,
 * Korean Resident Registration Numbers (RRN), credit card numbers, and IPv4 addresses.
 */
public final class PiiRegexScannerRedactor {

    public enum PiiType {
        EMAIL(Pattern.compile("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}")),
        RRN_KR(Pattern.compile("\\b\\d{6}-[1-4]\\d{6}\\b")),
        PHONE_KR(Pattern.compile("\\b01[016789]-\\d{3,4}-\\d{4}\\b")),
        CREDIT_CARD(Pattern.compile("\\b(?:\\d{4}-){3}\\d{4}\\b")),
        IPV4(Pattern.compile("\\b(?:(?:25[0-5]|2[0-4]\\d|[01]?\\d\\d?)\\.){3}(?:25[0-5]|2[0-4]\\d|[01]?\\d\\d?)\\b"));

        private final Pattern pattern;

        PiiType(Pattern pattern) {
            this.pattern = pattern;
        }

        public Pattern pattern() {
            return pattern;
        }
    }

    public record PiiFinding(PiiType type, int start, int end, String matchedValue) {}

    private PiiRegexScannerRedactor() {}

    public static List<PiiFinding> scan(String text) {
        Objects.requireNonNull(text, "text cannot be null");
        List<PiiFinding> findings = new ArrayList<>();
        for (PiiType type : PiiType.values()) {
            Matcher m = type.pattern().matcher(text);
            while (m.find()) {
                findings.add(new PiiFinding(type, m.start(), m.end(), m.group()));
            }
        }
        findings.sort(Comparator.comparingInt(PiiFinding::start).thenComparingInt(f -> -f.end()));
        return List.copyOf(findings);
    }

    public static String redact(String text) {
        Objects.requireNonNull(text, "text cannot be null");
        String result = text;
        for (PiiType type : PiiType.values()) {
            result = type.pattern().matcher(result).replaceAll("[REDACTED:" + type.name() + "]");
        }
        return result;
    }
}
