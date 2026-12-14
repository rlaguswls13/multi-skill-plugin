package com.msp.bin.pbwire;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Schema-less Protocol Buffers binary wire-format encoder &amp; decoder (Pure Java 21).
 * Supports wire types 0 (Varint), 1 (64-bit), 2 (Length-delimited), and 5 (32-bit).
 */
public final class ProtobufWireCodec {

    public enum WireType {
        VARINT(0), FIXED64(1), LENGTH_DELIMITED(2), FIXED32(5);

        private final int code;
        WireType(int code) { this.code = code; }
        public int code() { return code; }

        public static WireType fromCode(int code) {
            return switch (code) {
                case 0 -> VARINT;
                case 1 -> FIXED64;
                case 2 -> LENGTH_DELIMITED;
                case 5 -> FIXED32;
                default -> throw new IllegalArgumentException("Unsupported wire type: " + code);
            };
        }
    }

    public record WireField(int fieldNumber, WireType wireType, long numericValue, byte[] bytesValue) {
        public String asUtf8String() {
            return new String(Objects.requireNonNull(bytesValue, "not length-delimited"), StandardCharsets.UTF_8);
        }
    }

    private ProtobufWireCodec() {
    }

    public static WireField varint(int fieldNumber, long value) {
        return new WireField(fieldNumber, WireType.VARINT, value, null);
    }

    public static WireField fixed64(int fieldNumber, long value) {
        return new WireField(fieldNumber, WireType.FIXED64, value, null);
    }

    public static WireField fixed32(int fieldNumber, int value) {
        return new WireField(fieldNumber, WireType.FIXED32, value & 0xFFFFFFFFL, null);
    }

    public static WireField bytes(int fieldNumber, byte[] data) {
        return new WireField(fieldNumber, WireType.LENGTH_DELIMITED, 0L, Objects.requireNonNull(data).clone());
    }

    public static WireField string(int fieldNumber, String utf8) {
        return bytes(fieldNumber, Objects.requireNonNull(utf8).getBytes(StandardCharsets.UTF_8));
    }

    public static byte[] encode(List<WireField> fields) {
        Objects.requireNonNull(fields, "fields");
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (WireField f : fields) {
            if (f.fieldNumber() <= 0) throw new IllegalArgumentException("fieldNumber must be >= 1");
            long tag = ((long) f.fieldNumber() << 3) | f.wireType().code();
            writeVarint(out, tag);
            switch (f.wireType()) {
                case VARINT -> writeVarint(out, f.numericValue());
                case FIXED64 -> {
                    long v = f.numericValue();
                    for (int i = 0; i < 8; i++) out.write((int) ((v >>> (i * 8)) & 0xFF));
                }
                case FIXED32 -> {
                    int v = (int) f.numericValue();
                    for (int i = 0; i < 4; i++) out.write((v >>> (i * 8)) & 0xFF);
                }
                case LENGTH_DELIMITED -> {
                    byte[] data = f.bytesValue();
                    writeVarint(out, data.length);
                    out.writeBytes(data);
                }
            }
        }
        return out.toByteArray();
    }

    public static List<WireField> decode(byte[] raw) {
        Objects.requireNonNull(raw, "raw");
        List<WireField> result = new ArrayList<>();
        int[] pos = {0};
        while (pos[0] < raw.length) {
            long tag = readVarint(raw, pos);
            int fieldNum = (int) (tag >>> 3);
            WireType wt = WireType.fromCode((int) (tag & 0x07));
            switch (wt) {
                case VARINT -> result.add(varint(fieldNum, readVarint(raw, pos)));
                case FIXED64 -> {
                    if (pos[0] + 8 > raw.length) throw new IllegalArgumentException("Truncated fixed64");
                    long v = 0;
                    for (int i = 0; i < 8; i++) v |= ((long) (raw[pos[0]++] & 0xFF)) << (i * 8);
                    result.add(fixed64(fieldNum, v));
                }
                case FIXED32 -> {
                    if (pos[0] + 4 > raw.length) throw new IllegalArgumentException("Truncated fixed32");
                    int v = 0;
                    for (int i = 0; i < 4; i++) v |= (raw[pos[0]++] & 0xFF) << (i * 8);
                    result.add(fixed32(fieldNum, v));
                }
                case LENGTH_DELIMITED -> {
                    int len = (int) readVarint(raw, pos);
                    if (len < 0 || pos[0] + len > raw.length) throw new IllegalArgumentException("Truncated bytes field");
                    byte[] slice = new byte[len];
                    System.arraycopy(raw, pos[0], slice, 0, len);
                    pos[0] += len;
                    result.add(new WireField(fieldNum, WireType.LENGTH_DELIMITED, 0L, slice));
                }
            }
        }
        return List.copyOf(result);
    }

    private static void writeVarint(ByteArrayOutputStream out, long value) {
        long v = value;
        while ((v & ~0x7FL) != 0) {
            out.write((int) ((v & 0x7F) | 0x80));
            v >>>= 7;
        }
        out.write((int) v);
    }

    private static long readVarint(byte[] raw, int[] pos) {
        long result = 0;
        int shift = 0;
        while (pos[0] < raw.length) {
            int b = raw[pos[0]++] & 0xFF;
            result |= (long) (b & 0x7F) << shift;
            if ((b & 0x80) == 0) return result;
            shift += 7;
            if (shift >= 64) throw new IllegalArgumentException("Malformed varint");
        }
        throw new IllegalArgumentException("Truncated varint");
    }
}
