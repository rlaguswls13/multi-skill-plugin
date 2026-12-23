package com.msp.fmt.cssstyle;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Pure Java 21 CSS inline style parser, normalizer, and safe property sanitizer.
 */
public final class CssInlineStyleParser {

    private CssInlineStyleParser() {
    }

    public static Map<String, String> parse(String inlineStyle) {
        Objects.requireNonNull(inlineStyle, "inlineStyle must not be null");
        Map<String, String> map = new LinkedHashMap<>();
        for (String decl : inlineStyle.split(";")) {
            int colon = decl.indexOf(':');
            if (colon <= 0) {
                continue;
            }
            String prop = decl.substring(0, colon).trim().toLowerCase(Locale.ROOT);
            String val = decl.substring(colon + 1).trim();
            if (!prop.isEmpty() && !val.isEmpty()) {
                map.put(prop, val);
            }
        }
        return Collections.unmodifiableMap(map);
    }

    public static String sanitize(String inlineStyle, Set<String> allowedProperties) {
        Objects.requireNonNull(allowedProperties, "allowedProperties must not be null");
        Set<String> normalizedAllowed = allowedProperties.stream()
                .map(p -> p.toLowerCase(Locale.ROOT))
                .collect(Collectors.toSet());
        Map<String, String> parsed = parse(inlineStyle);
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, String> e : parsed.entrySet()) {
            if (!normalizedAllowed.contains(e.getKey()) || isUnsafeValue(e.getValue())) {
                continue;
            }
            if (!sb.isEmpty()) {
                sb.append("; ");
            }
            sb.append(e.getKey()).append(": ").append(e.getValue());
        }
        return sb.toString();
    }

    public static boolean isUnsafeValue(String value) {
        String lower = value.toLowerCase(Locale.ROOT).replaceAll("\\s+", "");
        return lower.contains("javascript:")
                || lower.contains("expression(")
                || lower.contains("url(")
                || lower.contains("@import")
                || lower.contains("behavior:");
    }
}
