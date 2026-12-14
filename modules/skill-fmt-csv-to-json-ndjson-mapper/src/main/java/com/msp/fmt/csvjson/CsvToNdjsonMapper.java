package com.msp.fmt.csvjson;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Converts RFC 4180 CSV (with quoted fields and embedded commas/quotes) into JSON objects,
 * JSON arrays, or newline-delimited JSON (NDJSON) with optional primitive type inference.
 */
public final class CsvToNdjsonMapper {

    private CsvToNdjsonMapper() {}

    public static String toNdjson(String csv, boolean inferTypes) {
        List<String> objects = toJsonObjects(csv, inferTypes);
        return String.join("\n", objects);
    }

    public static String toJsonArray(String csv, boolean inferTypes) {
        return "[" + String.join(",", toJsonObjects(csv, inferTypes)) + "]";
    }

    public static List<String> toJsonObjects(String csv, boolean inferTypes) {
        Objects.requireNonNull(csv, "csv");
        List<List<String>> rows = parseCsv(csv);
        if (rows.size() < 2) return List.of();
        List<String> headers = rows.get(0);
        List<String> result = new ArrayList<>(rows.size() - 1);
        for (int r = 1; r < rows.size(); r++) {
            List<String> row = rows.get(r);
            StringBuilder sb = new StringBuilder("{");
            for (int c = 0; c < headers.size(); c++) {
                if (c > 0) sb.append(',');
                sb.append('"').append(escapeJson(headers.get(c))).append("\":");
                String val = c < row.size() ? row.get(c) : "";
                sb.append(formatJsonValue(val, inferTypes));
            }
            sb.append('}');
            result.add(sb.toString());
        }
        return result;
    }

    private static String formatJsonValue(String val, boolean inferTypes) {
        if (inferTypes) {
            if (val.isEmpty()) return "null";
            if (val.equals("true") || val.equals("false")) return val;
            if (val.matches("-?\\d+(\\.\\d+)?")) return val;
        }
        return "\"" + escapeJson(val) + "\"";
    }

    private static String escapeJson(String s) {
        return s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "\\r");
    }

    public static List<List<String>> parseCsv(String csv) {
        List<List<String>> rows = new ArrayList<>();
        List<String> row = new ArrayList<>();
        StringBuilder field = new StringBuilder();
        boolean inQuotes = false;
        for (int i = 0; i < csv.length(); i++) {
            char c = csv.charAt(i);
            if (inQuotes) {
                if (c == '"') {
                    if (i + 1 < csv.length() && csv.charAt(i + 1) == '"') {
                        field.append('"');
                        i++;
                    } else {
                        inQuotes = false;
                    }
                } else {
                    field.append(c);
                }
            } else {
                if (c == '"') {
                    inQuotes = true;
                } else if (c == ',') {
                    row.add(field.toString());
                    field.setLength(0);
                } else if (c == '\n') {
                    row.add(field.toString());
                    field.setLength(0);
                    if (!(row.size() == 1 && row.get(0).isEmpty())) rows.add(row);
                    row = new ArrayList<>();
                } else if (c != '\r') {
                    field.append(c);
                }
            }
        }
        if (field.length() > 0 || !row.isEmpty()) {
            row.add(field.toString());
            rows.add(row);
        }
        return rows;
    }
}
