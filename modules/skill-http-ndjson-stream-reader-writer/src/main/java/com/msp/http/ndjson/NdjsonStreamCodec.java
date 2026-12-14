package com.msp.http.ndjson;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.Reader;
import java.io.StringReader;
import java.io.StringWriter;
import java.io.Writer;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * NDJSON (application/x-ndjson) streaming reader &amp; writer (Pure Java 21, zero dependencies).
 */
public final class NdjsonStreamCodec {

    private NdjsonStreamCodec() {
    }

    public static void writeAll(Iterable<String> jsonItems, Writer writer) throws IOException {
        Objects.requireNonNull(jsonItems, "jsonItems");
        Objects.requireNonNull(writer, "writer");
        for (String item : jsonItems) {
            if (item == null) {
                throw new IllegalArgumentException("NDJSON item must not be null");
            }
            String compacted = compactSingleLine(item);
            writer.write(compacted);
            writer.write('\n');
        }
        writer.flush();
    }

    public static String writeToString(Iterable<String> jsonItems) {
        StringWriter sw = new StringWriter();
        try {
            writeAll(jsonItems, sw);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        return sw.toString();
    }

    public static long readStream(Reader reader, Consumer<String> itemConsumer) throws IOException {
        Objects.requireNonNull(reader, "reader");
        Objects.requireNonNull(itemConsumer, "itemConsumer");
        long count = 0;
        BufferedReader br = reader instanceof BufferedReader b ? b : new BufferedReader(reader);
        String line;
        while ((line = br.readLine()) != null) {
            String trimmed = line.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            validateJsonLine(trimmed);
            itemConsumer.accept(trimmed);
            count++;
        }
        return count;
    }

    public static List<String> readAll(String ndjson) {
        Objects.requireNonNull(ndjson, "ndjson");
        List<String> items = new ArrayList<>();
        try {
            readStream(new StringReader(ndjson), items::add);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        return List.copyOf(items);
    }

    private static String compactSingleLine(String json) {
        String trimmed = json.trim();
        validateJsonLine(trimmed);
        StringBuilder sb = new StringBuilder(trimmed.length());
        boolean inStr = false;
        for (int i = 0; i < trimmed.length(); i++) {
            char c = trimmed.charAt(i);
            if (c == '"' && (i == 0 || trimmed.charAt(i - 1) != '\\')) {
                inStr = !inStr;
            }
            if (!inStr && (c == '\n' || c == '\r')) {
                continue;
            }
            sb.append(c);
        }
        return sb.toString();
    }

    private static void validateJsonLine(String line) {
        if (line.isEmpty()) {
            throw new IllegalArgumentException("Empty NDJSON value");
        }
        char first = line.charAt(0);
        boolean valid = (first == '{' && line.endsWith("}"))
                || (first == '[' && line.endsWith("]"))
                || (first == '"' && line.length() >= 2 && line.endsWith("\""))
                || line.equals("true")
                || line.equals("false")
                || line.equals("null")
                || first == '-' || Character.isDigit(first);
        if (!valid) {
            throw new IllegalArgumentException("Invalid NDJSON value: " + line);
        }
    }
}
