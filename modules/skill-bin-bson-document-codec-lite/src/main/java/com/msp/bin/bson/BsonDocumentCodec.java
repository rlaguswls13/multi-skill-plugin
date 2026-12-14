package com.msp.bin.bson;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Lightweight BSON 1.1 binary document codec supporting Double, String, Document, Array,
 * Boolean, Null, Int32, and Int64 (Pure Java 21, deterministic LinkedHashMap).
 */
public final class BsonDocumentCodec {

    private static final byte TYPE_DOUBLE = 0x01;
    private static final byte TYPE_STRING = 0x02;
    private static final byte TYPE_DOCUMENT = 0x03;
    private static final byte TYPE_ARRAY = 0x04;
    private static final byte TYPE_BOOLEAN = 0x08;
    private static final byte TYPE_NULL = 0x0A;
    private static final byte TYPE_INT32 = 0x10;
    private static final byte TYPE_INT64 = 0x12;

    private BsonDocumentCodec() {
    }

    public static byte[] encode(Map<String, ?> document) {
        Objects.requireNonNull(document, "document");
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        for (Map.Entry<String, ?> e : document.entrySet()) {
            encodeElement(body, e.getKey(), e.getValue());
        }
        body.write(0x00);
        byte[] content = body.toByteArray();
        ByteArrayOutputStream full = new ByteArrayOutputStream(4 + content.length);
        writeInt32LE(full, 4 + content.length);
        full.writeBytes(content);
        return full.toByteArray();
    }

    @SuppressWarnings("unchecked")
    private static void encodeElement(ByteArrayOutputStream out, String key, Object val) {
        byte[] keyBytes = Objects.requireNonNull(key, "key").getBytes(StandardCharsets.UTF_8);
        if (val == null) {
            out.write(TYPE_NULL);
            out.writeBytes(keyBytes);
            out.write(0x00);
        } else if (val instanceof String s) {
            out.write(TYPE_STRING);
            out.writeBytes(keyBytes);
            out.write(0x00);
            byte[] strBytes = s.getBytes(StandardCharsets.UTF_8);
            writeInt32LE(out, strBytes.length + 1);
            out.writeBytes(strBytes);
            out.write(0x00);
        } else if (val instanceof Integer n) {
            out.write(TYPE_INT32);
            out.writeBytes(keyBytes);
            out.write(0x00);
            writeInt32LE(out, n);
        } else if (val instanceof Long n) {
            out.write(TYPE_INT64);
            out.writeBytes(keyBytes);
            out.write(0x00);
            writeInt64LE(out, n);
        } else if (val instanceof Double d) {
            out.write(TYPE_DOUBLE);
            out.writeBytes(keyBytes);
            out.write(0x00);
            writeInt64LE(out, Double.doubleToRawLongBits(d));
        } else if (val instanceof Boolean b) {
            out.write(TYPE_BOOLEAN);
            out.writeBytes(keyBytes);
            out.write(0x00);
            out.write(b ? 1 : 0);
        } else if (val instanceof Map<?, ?> nested) {
            out.write(TYPE_DOCUMENT);
            out.writeBytes(keyBytes);
            out.write(0x00);
            out.writeBytes(encode((Map<String, ?>) nested));
        } else if (val instanceof List<?> list) {
            out.write(TYPE_ARRAY);
            out.writeBytes(keyBytes);
            out.write(0x00);
            Map<String, Object> arrDoc = new LinkedHashMap<>();
            for (int i = 0; i < list.size(); i++) arrDoc.put(String.valueOf(i), list.get(i));
            out.writeBytes(encode(arrDoc));
        } else {
            throw new IllegalArgumentException("Unsupported BSON value type: " + val.getClass().getName());
        }
    }

    public static Map<String, Object> decode(byte[] bson) {
        Objects.requireNonNull(bson, "bson");
        int[] pos = {0};
        return readDocument(bson, pos);
    }

    private static Map<String, Object> readDocument(byte[] buf, int[] pos) {
        int start = pos[0];
        if (start + 5 > buf.length) throw new IllegalArgumentException("Truncated BSON document");
        int docSize = readInt32LE(buf, pos);
        int end = start + docSize;
        if (docSize < 5 || end > buf.length || buf[end - 1] != 0x00) {
            throw new IllegalArgumentException("Invalid BSON document size or terminator");
        }
        Map<String, Object> map = new LinkedHashMap<>();
        while (pos[0] < end - 1) {
            byte type = buf[pos[0]++];
            String key = readCString(buf, pos, end);
            Object val = switch (type) {
                case TYPE_DOUBLE -> Double.longBitsToDouble(readInt64LE(buf, pos));
                case TYPE_STRING -> {
                    int len = readInt32LE(buf, pos);
                    if (len < 1 || pos[0] + len > end) throw new IllegalArgumentException("Invalid BSON string");
                    String s = new String(buf, pos[0], len - 1, StandardCharsets.UTF_8);
                    pos[0] += len;
                    yield s;
                }
                case TYPE_DOCUMENT -> readDocument(buf, pos);
                case TYPE_ARRAY -> new ArrayList<>(readDocument(buf, pos).values());
                case TYPE_BOOLEAN -> buf[pos[0]++] != 0;
                case TYPE_NULL -> null;
                case TYPE_INT32 -> readInt32LE(buf, pos);
                case TYPE_INT64 -> readInt64LE(buf, pos);
                default -> throw new IllegalArgumentException("Unsupported BSON element type: 0x" + Integer.toHexString(type & 0xFF));
            };
            map.put(key, val);
        }
        pos[0]++; // consume 0x00 terminator
        return map;
    }

    private static String readCString(byte[] buf, int[] pos, int limit) {
        int start = pos[0];
        while (pos[0] < limit && buf[pos[0]] != 0x00) pos[0]++;
        if (pos[0] >= limit) throw new IllegalArgumentException("Unterminated BSON cstring");
        String s = new String(buf, start, pos[0] - start, StandardCharsets.UTF_8);
        pos[0]++;
        return s;
    }

    private static void writeInt32LE(ByteArrayOutputStream out, int v) {
        for (int i = 0; i < 4; i++) out.write((v >>> (i * 8)) & 0xFF);
    }

    private static void writeInt64LE(ByteArrayOutputStream out, long v) {
        for (int i = 0; i < 8; i++) out.write((int) ((v >>> (i * 8)) & 0xFF));
    }

    private static int readInt32LE(byte[] buf, int[] pos) {
        int v = 0;
        for (int i = 0; i < 4; i++) v |= (buf[pos[0]++] & 0xFF) << (i * 8);
        return v;
    }

    private static long readInt64LE(byte[] buf, int[] pos) {
        long v = 0;
        for (int i = 0; i < 8; i++) v |= ((long) (buf[pos[0]++] & 0xFF)) << (i * 8);
        return v;
    }
}
