package com.msp.bin.smile;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Pure Java 21 lightweight Smile Binary JSON codec supporting the 4-byte Smile header
 * ({@code 0x3A 0x29 0x0A 0x00}), flat string/long/boolean/null maps, and ZigZag VInt encoding.
 */
public final class SmileBinaryJsonLite {

    private static final byte[] HEADER = {0x3A, 0x29, 0x0A, 0x00};
    private static final int TOK_NULL = 0x21;
    private static final int TOK_FALSE = 0x22;
    private static final int TOK_TRUE = 0x23;
    private static final int TOK_INT = 0x24;
    private static final int TOK_STRING = 0xE0;
    private static final int TOK_START_OBJECT = 0xFA;
    private static final int TOK_END_OBJECT = 0xFB;

    private SmileBinaryJsonLite() {}

    public static byte[] encodeObject(Map<String, Object> map) {
        Objects.requireNonNull(map, "map");
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.writeBytes(HEADER);
        out.write(TOK_START_OBJECT);
        for (Map.Entry<String, Object> e : map.entrySet()) {
            writeUtf8(out, Objects.requireNonNull(e.getKey(), "key"));
            Object v = e.getValue();
            if (v == null) {
                out.write(TOK_NULL);
            } else if (v instanceof Boolean b) {
                out.write(b ? TOK_TRUE : TOK_FALSE);
            } else if (v instanceof Number n) {
                out.write(TOK_INT);
                writeZigZagVInt(out, n.longValue());
            } else {
                out.write(TOK_STRING);
                writeUtf8(out, String.valueOf(v));
            }
        }
        out.write(TOK_END_OBJECT);
        return out.toByteArray();
    }

    public static Map<String, Object> decodeObject(byte[] data) {
        Objects.requireNonNull(data, "data");
        if (data.length < 6 || data[0] != HEADER[0] || data[1] != HEADER[1] || data[2] != HEADER[2]) {
            throw new IllegalArgumentException("Invalid Smile binary header");
        }
        int[] pos = {4};
        if ((data[pos[0]++] & 0xff) != TOK_START_OBJECT) {
            throw new IllegalArgumentException("Expected Smile START_OBJECT");
        }
        Map<String, Object> map = new LinkedHashMap<>();
        while (pos[0] < data.length) {
            int next = data[pos[0]] & 0xff;
            if (next == TOK_END_OBJECT) {
                pos[0]++;
                return map;
            }
            String key = readUtf8(data, pos);
            int tok = data[pos[0]++] & 0xff;
            Object val = switch (tok) {
                case TOK_NULL -> null;
                case TOK_FALSE -> Boolean.FALSE;
                case TOK_TRUE -> Boolean.TRUE;
                case TOK_INT -> readZigZagVInt(data, pos);
                case TOK_STRING -> readUtf8(data, pos);
                default -> throw new IllegalArgumentException("Unsupported Smile token: 0x" + Integer.toHexString(tok));
            };
            map.put(key, val);
        }
        throw new IllegalArgumentException("Missing Smile END_OBJECT");
    }

    private static void writeUtf8(ByteArrayOutputStream out, String s) {
        byte[] bytes = s.getBytes(StandardCharsets.UTF_8);
        writeZigZagVInt(out, bytes.length);
        out.writeBytes(bytes);
    }

    private static String readUtf8(byte[] data, int[] pos) {
        int len = (int) readZigZagVInt(data, pos);
        if (len < 0 || pos[0] + len > data.length) throw new IllegalArgumentException("Truncated UTF-8 string");
        String s = new String(data, pos[0], len, StandardCharsets.UTF_8);
        pos[0] += len;
        return s;
    }

    private static void writeZigZagVInt(ByteArrayOutputStream out, long v) {
        long zz = (v << 1) ^ (v >> 63);
        while ((zz & ~0x7fL) != 0) {
            out.write((int) (zz & 0x7fL));
            zz >>>= 7;
        }
        out.write((int) (zz | 0x80L));
    }

    private static long readZigZagVInt(byte[] data, int[] pos) {
        long result = 0;
        int shift = 0;
        while (pos[0] < data.length) {
            int b = data[pos[0]++] & 0xff;
            result |= (long) (b & 0x7f) << shift;
            if ((b & 0x80) != 0) return (result >>> 1) ^ -(result & 1L);
            shift += 7;
        }
        throw new IllegalArgumentException("Truncated VInt");
    }
}
