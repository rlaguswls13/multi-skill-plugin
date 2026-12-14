package com.msp.fmt.tsvschema;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Infers column physical/logical types ({@code BOOLEAN}, {@code INT64}, {@code DOUBLE}, {@code UTF8})
 * and nullable flags from TSV sample rows, outputting a Parquet-style message schema definition.
 */
public final class TsvParquetSchemaInfer {

    public enum ColumnType { BOOLEAN, INT64, DOUBLE, UTF8 }

    public record ColumnSchema(String name, ColumnType type, boolean nullable) {}

    private TsvParquetSchemaInfer() {}

    public static List<ColumnSchema> infer(String tsv) {
        Objects.requireNonNull(tsv, "tsv");
        String[] lines = tsv.split("\\r?\\n");
        if (lines.length == 0 || lines[0].isBlank()) return List.of();
        String[] headers = lines[0].split("\t", -1);
        int cols = headers.length;
        boolean[] seenAny = new boolean[cols];
        boolean[] nullable = new boolean[cols];
        boolean[] canBool = new boolean[cols];
        boolean[] canInt = new boolean[cols];
        boolean[] canDouble = new boolean[cols];
        for (int i = 0; i < cols; i++) {
            canBool[i] = true;
            canInt[i] = true;
            canDouble[i] = true;
        }

        for (int r = 1; r < lines.length; r++) {
            if (lines[r].isEmpty()) continue;
            String[] parts = lines[r].split("\t", -1);
            for (int c = 0; c < cols; c++) {
                String val = c < parts.length ? parts[c].trim() : "";
                if (val.isEmpty() || val.equalsIgnoreCase("null") || val.equals("\\N")) {
                    nullable[c] = true;
                    continue;
                }
                seenAny[c] = true;
                if (canBool[c] && !val.equalsIgnoreCase("true") && !val.equalsIgnoreCase("false")) {
                    canBool[c] = false;
                }
                if (canInt[c]) {
                    try { Long.parseLong(val); } catch (NumberFormatException e) { canInt[c] = false; }
                }
                if (canDouble[c]) {
                    try { Double.parseDouble(val); } catch (NumberFormatException e) { canDouble[c] = false; }
                }
            }
        }

        List<ColumnSchema> schemas = new ArrayList<>(cols);
        for (int c = 0; c < cols; c++) {
            ColumnType type;
            if (!seenAny[c]) type = ColumnType.UTF8;
            else if (canBool[c]) type = ColumnType.BOOLEAN;
            else if (canInt[c]) type = ColumnType.INT64;
            else if (canDouble[c]) type = ColumnType.DOUBLE;
            else type = ColumnType.UTF8;
            schemas.add(new ColumnSchema(headers[c].trim(), type, nullable[c]));
        }
        return schemas;
    }

    public static String toParquetMessageDdl(String messageName, List<ColumnSchema> columns) {
        StringBuilder sb = new StringBuilder("message ").append(messageName).append(" {\n");
        for (ColumnSchema col : columns) {
            String rep = col.nullable() ? "optional" : "required";
            String physical = switch (col.type()) {
                case BOOLEAN -> "boolean";
                case INT64 -> "int64";
                case DOUBLE -> "double";
                case UTF8 -> "binary (UTF8)";
            };
            sb.append("  ").append(rep).append(' ').append(physical).append(' ').append(col.name()).append(";\n");
        }
        sb.append('}');
        return sb.toString();
    }
}
