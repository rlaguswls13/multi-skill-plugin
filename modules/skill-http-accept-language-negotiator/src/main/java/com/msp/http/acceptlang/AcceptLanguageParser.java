package com.msp.http.acceptlang;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * RFC 9110 Accept-Language header parser with strict q-value validation and stable priority sorting.
 */
public final class AcceptLanguageParser {

    // RFC 9110 §12.4.2: qvalue = ( "0" [ "." 0*3DIGIT ] ) / ( "1" [ "." 0*3("0") ] )
    private static final Pattern QVALUE_PATTERN = Pattern.compile("^(?:0(?:\\.\\d{1,3})?|1(?:\\.0{1,3})?)$");
    // RFC 4647 basic language-range: (1*8ALPHA *("-" 1*8alphanum)) / "*"
    private static final Pattern RANGE_PATTERN = Pattern.compile("^(?:\\*|[A-Za-z]{1,8}(?:-[A-Za-z0-9]{1,8})*)$");

    private AcceptLanguageParser() {
    }

    /**
     * Parses an Accept-Language header into a list of {@link LanguageRange} sorted by descending quality
     * (ties preserve original header order).
     *
     * @param header raw Accept-Language header (null or blank returns empty list)
     * @return immutable sorted list of language ranges
     * @throws IllegalArgumentException if any tag or q-value violates RFC 9110 syntax
     */
    public static List<LanguageRange> parse(String header) {
        if (header == null || header.isBlank()) {
            return List.of();
        }
        String[] entries = header.split(",");
        List<LanguageRange> ranges = new ArrayList<>(entries.length);
        int index = 0;
        for (String rawEntry : entries) {
            String trimmed = rawEntry.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            String[] params = trimmed.split(";");
            String tag = params[0].trim();
            if (!RANGE_PATTERN.matcher(tag).matches()) {
                throw new IllegalArgumentException("Invalid Accept-Language range tag: " + tag);
            }
            double quality = 1.0;
            for (int i = 1; i < params.length; i++) {
                String param = params[i].trim();
                if (param.isEmpty()) {
                    continue;
                }
                int eq = param.indexOf('=');
                if (eq > 0) {
                    String key = param.substring(0, eq).trim().toLowerCase(Locale.ROOT);
                    String value = param.substring(eq + 1).trim();
                    if ("q".equals(key)) {
                        if (!QVALUE_PATTERN.matcher(value).matches()) {
                            throw new IllegalArgumentException("Invalid Accept-Language quality value: " + value);
                        }
                        quality = Double.parseDouble(value);
                    }
                }
            }
            ranges.add(new LanguageRange(tag, quality, index++));
        }
        ranges.sort(Comparator.comparingDouble(LanguageRange::quality).reversed()
                .thenComparingInt(LanguageRange::originalIndex));
        return List.copyOf(ranges);
    }
}
