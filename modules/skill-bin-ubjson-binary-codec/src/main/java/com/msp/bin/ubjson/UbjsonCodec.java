package com.msp.bin.ubjson;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * UBJSON (Universal Binary JSON Draft 12) lightweight encoder &amp; decoder (Pure Java 21).
 */
public final class UbjsonCodec {

    private UbjsonCodec() {
    }

    public static byte[] encode(Object value) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        writeValue(out, value);
        return out.toByteArray();
    }

    public static Object decode(byte[] raw) {
        Objects.requireNonNull(raw, "raw");
        int[] pos = {0};
        return readValue(raw, pos);
    }

    private static void writeValue(ByteArrayOutputStream out, Object val) {
        if (val == null) {
            out.write('Z');
        } else if (val instanceof Boolean b) {
            out.write(b ? 'T' : 'F');
        } else if (val instanceof Integer n) {
            out.write('l');
            writeInt32BE(out, n);
        } else if (val instanceof Long n) {
            out.write('L');
            writeInt64BE(out, n);
        } else if (val instanceof Double d) {
            out.write('D');
            writeInt64BE(out, Double.doubleToRawLongBits(d));
        } else if (val instanceof String s) {
            out.write('S');
            writeSizedUtf8(out, s);
        } else if (val instanceof List<?> list) {
            out.write('[');
            for (Object item : list) writeValue(out, item);
            out.write(']');
        } else if (val instanceof Map<?, ?> map) {
            out.write('{');
            for (Map.Entry<?, ?> e : map.entrySet()) {
                writeSizedUtf8(out, String.valueOf(e.getKey()));
                writeValue(out, e.getValue());
            }
            out.write('}');
        } else {
            throw new IllegalArgumentException("Unsupported UBJSON type: " + val.getClass().getName());
        }
    }

    private static Object readValue(byte[] buf, int[] pos) {
        if (pos[0] >= buf.length) throw new IllegalArgumentException("Unexpected EOF in UBJSON");
        byte marker = buf[pos[0]++];
        return switch (marker) {
            case 'Z' -> null;
            case 'T' -> Boolean.TRUE;
            case 'F' -> Boolean.FALSE;
            case 'i' -> (int) buf[pos[0]++];
            case 'U' -> buf[pos[0]++] & 0xFF;
            case 'I' -> ((buf[pos[0]++] & 0xFF) << 8) | (buf[pos[0]++] & 0xFF);
            case 'l' -> readInt32BE(buf, pos);
            case 'L' -> readInt64BE(buf, pos);
            case 'D' -> Double.longBitsToDouble(readInt64BE(buf, pos));
            case 'S' -> readSizedUtf8(buf, pos);
            case '[' -> {
                List<Object> list = new ArrayList<>();
                while (pos[0] < buf.length && buf[pos[0]] != ']') {
                    list.add(readValue(buf, pos));
                }
                if (pos[0] >= buf.length) throw new IllegalArgumentException("Unterminated UBJSON array");
                pos[0]++;
                yield list;
            }
            case '{' -> {
                Map<String, Object> map = new LinkedHashMap<>();
                while (pos[0] < buf.length && buf[pos[0]] != '}') {
                    String key = readSizedUtf8(buf, pos);
                    map.put(key, readValue(buf, pos));
                }
                if (pos[0] >= buf.length) throw new IllegalArgumentException("Unterminated UBJSON object");
                pos[0]++;
                yield map;
            }
            default -> throw new IllegalArgumentException("Unknown UBJSON marker: " + (char) marker);
        };
    }

    private static void writeSizedUtf8(ByteArrayOutputStream out, String s) {
        byte[] bytes = s.getBytes(StandardCharsets.UTF_8);
        out.write('l');
        writeInt32BE(out, bytes.length);
        out.writeBytes(bytes);
    }

    private static String readSizedUtf8(byte[] buf, int[] pos) {
        Object lenObj = readValue(buf, pos);
        int len = ((Number) lenObj).intValue();
        if (len < 0 || pos[0] + len > buf.length) throw new IllegalArgumentException("Invalid UBJSON string length");
        String s = new String(buf, pos[0], len, StandardCharsets.UTF_8);
        pos[0] += len;
        return s;
    }

    private static void writeInt32BE(ByteArrayOutputStream out, int v) {
        for (int i = 3; i >= 0; i--) out.write((v >>> (i * 8)) & 0xFF);
    }

    private static void writeInt64BE(ByteArrayOutputStream out, long v) {
        for (int i = 7; i >= 0; i--) out.write((int) ((v >>> (i * 8)) & 0xFF));
    }

    private static int readInt32BE(byte[] buf, int[] pos) {
        if (pos[0] + 4 > buf.length) throw new IllegalArgumentException("Truncated int32");
        int v = 0;
        for (int i = 0; i < 4; i++) v = (v << 8) | (buf[pos[0]++] & 0xFF);
        return v;
    }

    private static long readInt64BE(byte[] buf, int[] pos) {
        if (pos[0] + 8 > buf.length) throw new IllegalArgumentException("Truncated int64");
        long v = 0;
        for (int i = 0; i < 8; i++) v = (v << 8) | (buf[pos[0]++] & 0xFF);
        return v;
    }
}
