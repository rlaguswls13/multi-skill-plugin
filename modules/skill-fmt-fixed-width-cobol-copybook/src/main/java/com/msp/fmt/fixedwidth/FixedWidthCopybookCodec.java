package com.msp.fmt.fixedwidth;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Fixed-width banking/EDI/COBOL copybook record schema parser and formatter.
 */
public final class FixedWidthCopybookCodec {

    public enum Align { LEFT, RIGHT }

    public record FieldSpec(String name, int width, Align align, char padChar) {
        public FieldSpec {
            Objects.requireNonNull(name, "name must not be null");
            Objects.requireNonNull(align, "align must not be null");
            if (width <= 0) throw new IllegalArgumentException("width must be > 0");
        }
    }

    private final List<FieldSpec> fields;
    private final int recordLength;

    public FixedWidthCopybookCodec(List<FieldSpec> fields) {
        Objects.requireNonNull(fields, "fields must not be null");
        if (fields.isEmpty()) throw new IllegalArgumentException("fields must not be empty");
        this.fields = List.copyOf(fields);
        this.recordLength = fields.stream().mapToInt(FieldSpec::width).sum();
    }

    public int recordLength() {
        return recordLength;
    }

    public String format(Map<String, String> values) {
        Objects.requireNonNull(values, "values must not be null");
        StringBuilder sb = new StringBuilder(recordLength);
        for (FieldSpec f : fields) {
            String raw = values.getOrDefault(f.name(), "");
            if (raw.length() > f.width()) {
                throw new IllegalArgumentException("Field '" + f.name() + "' exceeds width " + f.width());
            }
            int pad = f.width() - raw.length();
            if (f.align() == Align.RIGHT) {
                for (int i = 0; i < pad; i++) sb.append(f.padChar());
                sb.append(raw);
            } else {
                sb.append(raw);
                for (int i = 0; i < pad; i++) sb.append(f.padChar());
            }
        }
        return sb.toString();
    }

    public Map<String, String> parse(String recordLine) {
        Objects.requireNonNull(recordLine, "recordLine must not be null");
        if (recordLine.length() < recordLength) {
            throw new IllegalArgumentException("Record length " + recordLine.length() + " < expected " + recordLength);
        }
        Map<String, String> out = new LinkedHashMap<>();
        int pos = 0;
        for (FieldSpec f : fields) {
            String slice = recordLine.substring(pos, pos + f.width());
            out.put(f.name(), stripPad(slice, f.align(), f.padChar()));
            pos += f.width();
        }
        return Collections.unmodifiableMap(out);
    }

    private static String stripPad(String slice, Align align, char pad) {
        if (align == Align.RIGHT) {
            int i = 0;
            while (i < slice.length() - 1 && slice.charAt(i) == pad) i++;
            return slice.substring(i);
        } else {
            int end = slice.length();
            while (end > 0 && slice.charAt(end - 1) == pad) end--;
            return slice.substring(0, end);
        }
    }
}
