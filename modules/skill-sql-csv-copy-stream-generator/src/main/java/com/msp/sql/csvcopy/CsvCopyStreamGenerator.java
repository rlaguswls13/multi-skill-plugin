package com.msp.sql.csvcopy;

import java.io.IOException;
import java.io.StringWriter;
import java.io.Writer;
import java.util.List;
import java.util.Objects;

/**
 * Generates PostgreSQL {@code COPY FROM STDIN} (TEXT/CSV) and MySQL {@code LOAD DATA}
 * bulk-import rows with proper NULL marker and special character escaping.
 */
public final class CsvCopyStreamGenerator {

    public enum Format { POSTGRES_TEXT, CSV_RFC4180 }

    private final Format format;
    private final String nullMarker;

    public CsvCopyStreamGenerator(Format format, String nullMarker) {
        this.format = Objects.requireNonNull(format, "format");
        this.nullMarker = Objects.requireNonNull(nullMarker, "nullMarker");
    }

    public static CsvCopyStreamGenerator postgresText() {
        return new CsvCopyStreamGenerator(Format.POSTGRES_TEXT, "\\N");
    }

    public static CsvCopyStreamGenerator csvRfc4180() {
        return new CsvCopyStreamGenerator(Format.CSV_RFC4180, "");
    }

    public String formatRow(List<?> values) {
        Objects.requireNonNull(values, "values");
        StringWriter sw = new StringWriter();
        try {
            writeRow(sw, values);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        return sw.toString();
    }

    public void writeRow(Writer writer, List<?> values) throws IOException {
        Objects.requireNonNull(writer, "writer");
        Objects.requireNonNull(values, "values");
        char delim = format == Format.POSTGRES_TEXT ? '\t' : ',';
        for (int i = 0; i < values.size(); i++) {
            if (i > 0) writer.write(delim);
            Object v = values.get(i);
            if (v == null) {
                writer.write(nullMarker);
            } else if (format == Format.POSTGRES_TEXT) {
                writer.write(escapePgText(String.valueOf(v)));
            } else {
                writer.write(escapeCsv(String.valueOf(v)));
            }
        }
        writer.write('\n');
    }

    private static String escapePgText(String s) {
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '\\' -> sb.append("\\\\");
                case '\t' -> sb.append("\\t");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                default -> sb.append(c);
            }
        }
        return sb.toString();
    }

    private static String escapeCsv(String s) {
        boolean needsQuote = s.indexOf(',') >= 0 || s.indexOf('"') >= 0 || s.indexOf('\n') >= 0 || s.indexOf('\r') >= 0;
        if (!needsQuote) return s;
        return "\"" + s.replace("\"", "\"\"") + "\"";
    }
}
