package com.msp.fmt.avrocompat;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Avro record schema compatibility checker validating {@code BACKWARD}, {@code FORWARD},
 * and {@code FULL} schema evolution rules including field defaults and numeric type promotions.
 */
public final class AvroSchemaCompatChecker {

    public enum Mode { BACKWARD, FORWARD, FULL }

    public record Field(String name, String type, boolean hasDefault) {
        public Field {
            Objects.requireNonNull(name, "name cannot be null");
            Objects.requireNonNull(type, "type cannot be null");
        }
    }

    public record RecordSchema(String name, List<Field> fields) {
        public RecordSchema {
            Objects.requireNonNull(name, "name cannot be null");
            fields = List.copyOf(fields);
        }
    }

    public record CompatibilityResult(boolean compatible, List<String> violations) {}

    private AvroSchemaCompatChecker() {}

    public static CompatibilityResult check(RecordSchema oldSchema, RecordSchema newSchema, Mode mode) {
        Objects.requireNonNull(oldSchema, "oldSchema cannot be null");
        Objects.requireNonNull(newSchema, "newSchema cannot be null");
        Objects.requireNonNull(mode, "mode cannot be null");

        List<String> violations = new ArrayList<>();
        if (mode == Mode.BACKWARD || mode == Mode.FULL) {
            checkReaderCanReadWriter(newSchema, oldSchema, "BACKWARD", violations);
        }
        if (mode == Mode.FORWARD || mode == Mode.FULL) {
            checkReaderCanReadWriter(oldSchema, newSchema, "FORWARD", violations);
        }
        return new CompatibilityResult(violations.isEmpty(), List.copyOf(violations));
    }

    private static void checkReaderCanReadWriter(
            RecordSchema reader, RecordSchema writer, String label, List<String> violations) {
        if (!reader.name().equals(writer.name())) {
            violations.add(label + ": record name changed from " + writer.name() + " to " + reader.name());
        }
        Map<String, Field> writerFields = new LinkedHashMap<>();
        for (Field f : writer.fields()) {
            writerFields.put(f.name(), f);
        }
        for (Field rf : reader.fields()) {
            Field wf = writerFields.get(rf.name());
            if (wf == null) {
                if (!rf.hasDefault()) {
                    violations.add(label + ": reader field '" + rf.name() + "' missing in writer and has no default");
                }
            } else if (!isTypePromotable(wf.type(), rf.type())) {
                violations.add(label + ": incompatible type change on '" + rf.name() + "': " + wf.type() + " -> " + rf.type());
            }
        }
    }

    public static boolean isTypePromotable(String writerType, String readerType) {
        if (writerType.equals(readerType)) return true;
        return switch (writerType) {
            case "int" -> readerType.equals("long") || readerType.equals("float") || readerType.equals("double");
            case "long" -> readerType.equals("float") || readerType.equals("double");
            case "float" -> readerType.equals("double");
            case "string" -> readerType.equals("bytes");
            case "bytes" -> readerType.equals("string");
            default -> false;
        };
    }
}
