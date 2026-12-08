package com.msp.val.crlfguard;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Pure Java 21 HTTP response-splitting / CRLF injection guard detecting:
 * <ul>
 *   <li>Raw Carriage Return ({@code \r}) and Line Feed ({@code \n})</li>
 *   <li>URL-encoded {@code %0d} and {@code %0a} (case-insensitive)</li>
 *   <li>Unicode Line Separator ({@code \u2028}) and Paragraph Separator ({@code \u2029})</li>
 * </ul>
 * Provides both strict validation ({@link #requireSafe(String, String)}) and fixed-point sanitization ({@link #sanitize(String)}).
 */
public final class HeaderCrlfInjectionGuard {

    // RFC 7230 tchar token pattern for valid HTTP header field names
    private static final Pattern VALID_HEADER_NAME = Pattern.compile("^[!#$%&'*+\\-.^_`|~0-9A-Za-z]+$");

    // Combined pattern for single-pass sanitization
    private static final Pattern UNSAFE_SEQUENCE_PATTERN = Pattern.compile(
            "\\r|\\n|\\u2028|\\u2029|%0[dDaA]");

    private static final int MAX_SANITIZE_PASSES = 10;

    private HeaderCrlfInjectionGuard() {
    }

    /**
     * Inspects a string for raw CR/LF, URL-encoded {@code %0d}/{@code %0a}, and Unicode line/paragraph separators.
     */
    public static CrlfInspectionResult inspect(String value) {
        if (value == null) {
            throw new IllegalArgumentException("Input value must not be null");
        }
        List<CrlfFinding> findings = new ArrayList<>();
        int len = value.length();
        for (int i = 0; i < len; i++) {
            char c = value.charAt(i);
            if (c == '\r') {
                findings.add(new CrlfFinding("RAW_CR", i, "\\r"));
            } else if (c == '\n') {
                findings.add(new CrlfFinding("RAW_LF", i, "\\n"));
            } else if (c == '\u2028') {
                findings.add(new CrlfFinding("UNICODE_LINE_SEPARATOR", i, "\\u2028"));
            } else if (c == '\u2029') {
                findings.add(new CrlfFinding("UNICODE_PARAGRAPH_SEPARATOR", i, "\\u2029"));
            } else if (c == '%' && i + 2 < len && value.charAt(i + 1) == '0') {
                char hex = value.charAt(i + 2);
                if (hex == 'd' || hex == 'D') {
                    findings.add(new CrlfFinding("ENCODED_CR", i, value.substring(i, i + 3)));
                    i += 2;
                } else if (hex == 'a' || hex == 'A') {
                    findings.add(new CrlfFinding("ENCODED_LF", i, value.substring(i, i + 3)));
                    i += 2;
                }
            }
        }
        return findings.isEmpty() ? CrlfInspectionResult.ok() : CrlfInspectionResult.unsafe(findings);
    }

    public static boolean isSafe(String value) {
        return inspect(value).safe();
    }

    /**
     * Strict validation for a header value. Throws {@link CrlfInjectionException} if any unsafe sequence is present.
     */
    public static String requireSafeValue(String value) {
        CrlfInspectionResult result = inspect(value);
        if (!result.safe()) {
            throw new CrlfInjectionException(
                    "Unsafe HTTP header value: " + result.reason(), result.findings());
        }
        return value;
    }

    /**
     * Strict validation for an HTTP header name/value pair.
     * Rejects invalid RFC 7230 header names (e.g. containing colons, spaces, or CRLF) and unsafe header values.
     */
    public static String requireSafe(String headerName, String headerValue) {
        if (headerName == null || headerName.isBlank()) {
            throw new IllegalArgumentException("Header name must not be null or blank");
        }
        CrlfInspectionResult nameInspection = inspect(headerName);
        if (!nameInspection.safe()) {
            throw new CrlfInjectionException(
                    "Unsafe HTTP header name '" + headerName + "': " + nameInspection.reason(),
                    nameInspection.findings());
        }
        if (!VALID_HEADER_NAME.matcher(headerName).matches()) {
            throw new CrlfInjectionException(
                    "Invalid RFC 7230 HTTP header name: '" + headerName + "'", List.of());
        }
        return requireSafeValue(headerValue);
    }

    /**
     * Strict validation of all entries in a header map. Returns an unmodifiable validated copy.
     */
    public static Map<String, String> validateHeaders(Map<String, String> headers) {
        if (headers == null) {
            throw new IllegalArgumentException("Headers map must not be null");
        }
        Map<String, String> validated = new LinkedHashMap<>();
        for (Map.Entry<String, String> entry : headers.entrySet()) {
            String safeVal = requireSafe(entry.getKey(), entry.getValue());
            validated.put(entry.getKey(), safeVal);
        }
        return Collections.unmodifiableMap(validated);
    }

    /**
     * Sanitizes a header value by stripping all detected CRLF, URL-encoded {@code %0d}/{@code %0a},
     * and Unicode line/paragraph separators using fixed-point iteration to defeat nested bypasses.
     */
    public static String sanitize(String value) {
        return sanitize(value, "");
    }

    /**
     * Sanitizes a header value by replacing all detected unsafe sequences with {@code replacement}.
     */
    public static String sanitize(String value, String replacement) {
        if (value == null) {
            throw new IllegalArgumentException("Input value must not be null");
        }
        if (replacement == null) {
            throw new IllegalArgumentException("Replacement must not be null");
        }
        if (!isSafe(replacement)) {
            throw new IllegalArgumentException("Replacement string itself must not contain CRLF sequences");
        }
        String current = value;
        for (int pass = 0; pass < MAX_SANITIZE_PASSES; pass++) {
            String next = UNSAFE_SEQUENCE_PATTERN.matcher(current).replaceAll(java.util.regex.Matcher.quoteReplacement(replacement));
            if (next.equals(current)) {
                return current;
            }
            current = next;
        }
        return current;
    }
}
