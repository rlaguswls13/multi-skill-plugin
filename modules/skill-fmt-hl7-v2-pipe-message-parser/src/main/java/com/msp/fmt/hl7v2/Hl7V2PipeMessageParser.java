package com.msp.fmt.hl7v2;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Pure Java 21 HL7 v2.x pipe-delimited (|^~\&) segment and field parser.
 */
public final class Hl7V2PipeMessageParser {

    private Hl7V2PipeMessageParser() {
    }

    public record Hl7Segment(String name, List<String> fields) {
        /** 1-based HL7 field accessor (MSH-1 is field separator, PID-1 is first field after PID|). */
        public Optional<String> field(int oneBasedIndex) {
            if (oneBasedIndex < 1 || oneBasedIndex > fields.size()) {
                return Optional.empty();
            }
            return Optional.of(fields.get(oneBasedIndex - 1));
        }
    }

    public record Hl7Message(char fieldSeparator, char componentSeparator, List<Hl7Segment> segments) {
        public Optional<Hl7Segment> firstSegment(String segmentName) {
            return segments.stream().filter(s -> s.name().equals(segmentName)).findFirst();
        }

        public List<Hl7Segment> segments(String segmentName) {
            return segments.stream().filter(s -> s.name().equals(segmentName)).toList();
        }

        public Optional<String> getField(String segmentName, int fieldIndex) {
            return firstSegment(segmentName).flatMap(s -> s.field(fieldIndex));
        }

        public Optional<String> getComponent(String segmentName, int fieldIndex, int componentIndex) {
            if (componentIndex < 1) {
                return Optional.empty();
            }
            return getField(segmentName, fieldIndex).flatMap(val -> {
                String[] parts = val.split(Pattern.quote(String.valueOf(componentSeparator)), -1);
                return componentIndex <= parts.length ? Optional.of(parts[componentIndex - 1]) : Optional.empty();
            });
        }
    }

    public static Hl7Message parse(String raw) {
        Objects.requireNonNull(raw, "raw must not be null");
        String normalized = raw.replace("\r\n", "\r").replace("\n", "\r");
        String[] lines = normalized.split("\r");
        char fieldSep = '|';
        char compSep = '^';
        List<Hl7Segment> segments = new ArrayList<>();
        for (String line : lines) {
            if (line.isBlank()) {
                continue;
            }
            if (line.startsWith("MSH") && line.length() >= 5) {
                fieldSep = line.charAt(3);
                compSep = line.charAt(4);
                String[] rest = line.substring(4).split(Pattern.quote(String.valueOf(fieldSep)), -1);
                List<String> fields = new ArrayList<>(rest.length + 1);
                fields.add(String.valueOf(fieldSep));
                for (String r : rest) {
                    fields.add(r);
                }
                segments.add(new Hl7Segment("MSH", List.copyOf(fields)));
            } else {
                String[] parts = line.split(Pattern.quote(String.valueOf(fieldSep)), -1);
                String name = parts[0];
                List<String> fields = new ArrayList<>(Math.max(0, parts.length - 1));
                for (int i = 1; i < parts.length; i++) {
                    fields.add(parts[i]);
                }
                segments.add(new Hl7Segment(name, List.copyOf(fields)));
            }
        }
        return new Hl7Message(fieldSep, compSep, List.copyOf(segments));
    }
}
