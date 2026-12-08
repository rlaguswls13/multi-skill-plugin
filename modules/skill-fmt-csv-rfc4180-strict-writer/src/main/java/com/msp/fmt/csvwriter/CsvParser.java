package com.msp.fmt.csvwriter;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Pure Java 21 RFC 4180 strict CSV parser supporting quoted fields with embedded delimiters,
 * escaped double quotes ({@code ""}), and multiline CRLF/LF values.
 */
public final class CsvParser {

    private CsvParser() {
    }

    public static List<List<String>> parse(String csv) {
        return parse(csv, ',');
    }

    public static List<List<String>> parse(String csv, char delimiter) {
        Objects.requireNonNull(csv, "csv must not be null");
        if (delimiter == '"' || delimiter == '\r' || delimiter == '\n') {
            throw new IllegalArgumentException("Invalid CSV delimiter: " + delimiter);
        }
        List<List<String>> rows = new ArrayList<>();
        if (csv.isEmpty()) {
            return rows;
        }

        int len = csv.length();
        int pos = 0;
        while (pos < len) {
            List<String> row = new ArrayList<>();
            while (true) {
                if (pos < len && csv.charAt(pos) == '"') {
                    // Quoted field
                    pos++; // skip opening quote
                    StringBuilder field = new StringBuilder();
                    boolean closed = false;
                    while (pos < len) {
                        char c = csv.charAt(pos++);
                        if (c == '"') {
                            if (pos < len && csv.charAt(pos) == '"') {
                                field.append('"');
                                pos++;
                            } else {
                                closed = true;
                                break;
                            }
                        } else {
                            field.append(c);
                        }
                    }
                    if (!closed) {
                        throw new CsvParseException("Unterminated quoted field");
                    }
                    row.add(field.toString());
                    if (pos < len) {
                        char after = csv.charAt(pos);
                        if (after == delimiter) {
                            pos++;
                            continue;
                        } else if (after == '\r') {
                            pos++;
                            if (pos < len && csv.charAt(pos) == '\n') {
                                pos++;
                            }
                            break;
                        } else if (after == '\n') {
                            pos++;
                            break;
                        } else {
                            throw new CsvParseException("Unexpected character '" + after + "' after closing quote");
                        }
                    } else {
                        break;
                    }
                } else {
                    // Unquoted field
                    StringBuilder field = new StringBuilder();
                    boolean endOfRow = false;
                    while (pos < len) {
                        char c = csv.charAt(pos);
                        if (c == '"') {
                            throw new CsvParseException("Unexpected quote inside unquoted field");
                        }
                        if (c == delimiter) {
                            pos++;
                            break;
                        }
                        if (c == '\r') {
                            pos++;
                            if (pos < len && csv.charAt(pos) == '\n') {
                                pos++;
                            }
                            endOfRow = true;
                            break;
                        }
                        if (c == '\n') {
                            pos++;
                            endOfRow = true;
                            break;
                        }
                        field.append(c);
                        pos++;
                    }
                    row.add(field.toString());
                    if (endOfRow || pos >= len) {
                        // If line ended with a trailing delimiter right before EOF, add final empty field
                        if (!endOfRow && pos == len && csv.charAt(len - 1) == delimiter) {
                            row.add("");
                        }
                        break;
                    }
                }
            }
            rows.add(row);
        }
        return rows;
    }
}
