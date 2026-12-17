package com.msp.dsl.recordgen;

import java.util.List;
import java.util.Objects;

/**
 * Pure Java 21 {@code record} source-code generator.
 * Emits clean package declarations, imports, record component lists, and optional {@code Objects.requireNonNull} compact constructors.
 */
public final class JavaRecordCodeGenerator {

    public record FieldSpec(String type, String name, boolean nonNull) {
        public FieldSpec {
            if (type == null || type.isBlank()) throw new IllegalArgumentException("type blank");
            if (name == null || !name.matches("[a-zA-Z_][a-zA-Z0-9_]*")) {
                throw new IllegalArgumentException("Invalid field name: " + name);
            }
        }
    }

    private JavaRecordCodeGenerator() {
    }

    public static String generate(String packageName, String recordName, List<FieldSpec> fields) {
        if (recordName == null || !recordName.matches("[A-Z][a-zA-Z0-9_]*")) {
            throw new IllegalArgumentException("Invalid recordName: " + recordName);
        }
        Objects.requireNonNull(fields, "fields");
        boolean needsObjects = fields.stream().anyMatch(FieldSpec::nonNull);

        StringBuilder sb = new StringBuilder();
        if (packageName != null && !packageName.isBlank()) {
            sb.append("package ").append(packageName).append(";\n\n");
        }
        if (needsObjects) {
            sb.append("import java.util.Objects;\n\n");
        }
        sb.append("public record ").append(recordName).append("(\n");
        for (int i = 0; i < fields.size(); i++) {
            FieldSpec f = fields.get(i);
            sb.append("        ").append(f.type()).append(' ').append(f.name());
            if (i + 1 < fields.size()) sb.append(',');
            sb.append('\n');
        }
        sb.append(") {");
        if (needsObjects) {
            sb.append("\n    public ").append(recordName).append(" {\n");
            for (FieldSpec f : fields) {
                if (f.nonNull()) {
                    sb.append("        Objects.requireNonNull(").append(f.name()).append(", \"").append(f.name()).append("\");\n");
                }
            }
            sb.append("    }\n");
        }
        sb.append("}\n");
        return sb.toString();
    }
}
