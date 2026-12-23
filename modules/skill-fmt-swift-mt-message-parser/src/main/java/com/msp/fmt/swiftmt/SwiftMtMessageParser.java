package com.msp.fmt.swiftmt;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pure Java 21 SWIFT MT (MT103 / MT940 etc.) block and :tag: field parser.
 */
public final class SwiftMtMessageParser {

    private static final Pattern BLOCK_PATTERN = Pattern.compile("\\{(\\d):([\\s\\S]*?)\\}(?=\\{\\d:|$)");
    private static final Pattern TAG_LINE = Pattern.compile("^:(\\d{2}[A-Z]?):(.*)$");

    private SwiftMtMessageParser() {
    }

    public record SwiftMessage(Map<Integer, String> blocks, Map<String, List<String>> fields) {
        public Optional<String> block(int blockNumber) {
            return Optional.ofNullable(blocks.get(blockNumber));
        }

        public Optional<String> firstField(String tag) {
            List<String> values = fields.get(tag);
            return (values == null || values.isEmpty()) ? Optional.empty() : Optional.of(values.get(0));
        }

        public List<String> allFields(String tag) {
            return fields.getOrDefault(tag, List.of());
        }
    }

    public static SwiftMessage parse(String raw) {
        Objects.requireNonNull(raw, "raw must not be null");
        Map<Integer, String> blocks = new LinkedHashMap<>();
        String trimmed = raw.trim();
        Matcher m = BLOCK_PATTERN.matcher(trimmed);
        while (m.find()) {
            int num = Integer.parseInt(m.group(1));
            blocks.put(num, m.group(2));
        }

        Map<String, List<String>> fields = new LinkedHashMap<>();
        String block4 = blocks.get(4);
        if (block4 != null) {
            String[] lines = block4.replace("\r\n", "\n").replace("\r", "\n").split("\n");
            String currentTag = null;
            StringBuilder currentValue = new StringBuilder();
            for (String line : lines) {
                if ("-".equals(line.trim())) {
                    break;
                }
                Matcher tm = TAG_LINE.matcher(line);
                if (tm.matches()) {
                    if (currentTag != null) {
                        fields.computeIfAbsent(currentTag, k -> new ArrayList<>()).add(currentValue.toString());
                    }
                    currentTag = tm.group(1);
                    currentValue = new StringBuilder(tm.group(2));
                } else if (currentTag != null) {
                    currentValue.append('\n').append(line);
                }
            }
            if (currentTag != null) {
                fields.computeIfAbsent(currentTag, k -> new ArrayList<>()).add(currentValue.toString());
            }
        }
        Map<String, List<String>> immutableFields = new LinkedHashMap<>();
        fields.forEach((k, v) -> immutableFields.put(k, List.copyOf(v)));
        return new SwiftMessage(Collections.unmodifiableMap(blocks), Collections.unmodifiableMap(immutableFields));
    }
}
