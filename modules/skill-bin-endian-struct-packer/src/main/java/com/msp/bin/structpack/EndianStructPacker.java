package com.msp.bin.structpack;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Pure Java Python {@code struct.pack} / {@code struct.unpack}-style binary struct packer.
 * Prefix {@code >} (big-endian, default) or {@code <} (little-endian), followed by field codes:
 * {@code b} (int8), {@code B} (uint8), {@code h} (int16), {@code H} (uint16),
 * {@code i} (int32), {@code I} (uint32), {@code q} (int64), {@code f} (float32), {@code d} (float64).
 */
public final class EndianStructPacker {

    private EndianStructPacker() {
    }

    public static int calcSize(String format) {
        Objects.requireNonNull(format, "format");
        int start = (format.startsWith(">") || format.startsWith("<")) ? 1 : 0;
        int total = 0;
        for (int i = start; i < format.length(); i++) {
            total += switch (format.charAt(i)) {
                case 'b', 'B' -> 1;
                case 'h', 'H' -> 2;
                case 'i', 'I', 'f' -> 4;
                case 'q', 'd' -> 8;
                default -> throw new IllegalArgumentException("Unsupported format char: " + format.charAt(i));
            };
        }
        return total;
    }

    public static byte[] pack(String format, Object... values) {
        Objects.requireNonNull(format, "format");
        ByteOrder order = format.startsWith("<") ? ByteOrder.LITTLE_ENDIAN : ByteOrder.BIG_ENDIAN;
        int start = (format.startsWith(">") || format.startsWith("<")) ? 1 : 0;
        int fieldCount = format.length() - start;
        if (values == null || values.length != fieldCount) {
            throw new IllegalArgumentException("Expected " + fieldCount + " values");
        }
        ByteBuffer buf = ByteBuffer.allocate(calcSize(format)).order(order);
        for (int i = 0; i < fieldCount; i++) {
            char code = format.charAt(start + i);
            Number num = (Number) values[i];
            switch (code) {
                case 'b' -> buf.put(num.byteValue());
                case 'B' -> buf.put((byte) (num.intValue() & 0xFF));
                case 'h' -> buf.putShort(num.shortValue());
                case 'H' -> buf.putShort((short) (num.intValue() & 0xFFFF));
                case 'i' -> buf.putInt(num.intValue());
                case 'I' -> buf.putInt((int) (num.longValue() & 0xFFFFFFFFL));
                case 'q' -> buf.putLong(num.longValue());
                case 'f' -> buf.putFloat(num.floatValue());
                case 'd' -> buf.putDouble(num.doubleValue());
                default -> throw new IllegalArgumentException("Unsupported format char: " + code);
            }
        }
        return buf.array();
    }

    public static List<Number> unpack(String format, byte[] data) {
        Objects.requireNonNull(format, "format");
        Objects.requireNonNull(data, "data");
        int expected = calcSize(format);
        if (data.length != expected) {
            throw new IllegalArgumentException("Expected " + expected + " bytes, got " + data.length);
        }
        ByteOrder order = format.startsWith("<") ? ByteOrder.LITTLE_ENDIAN : ByteOrder.BIG_ENDIAN;
        int start = (format.startsWith(">") || format.startsWith("<")) ? 1 : 0;
        ByteBuffer buf = ByteBuffer.wrap(data).order(order);
        List<Number> out = new ArrayList<>(format.length() - start);
        for (int i = start; i < format.length(); i++) {
            switch (format.charAt(i)) {
                case 'b' -> out.add(buf.get());
                case 'B' -> out.add(buf.get() & 0xFF);
                case 'h' -> out.add(buf.getShort());
                case 'H' -> out.add(buf.getShort() & 0xFFFF);
                case 'i' -> out.add(buf.getInt());
                case 'I' -> out.add(buf.getInt() & 0xFFFFFFFFL);
                case 'q' -> out.add(buf.getLong());
                case 'f' -> out.add(buf.getFloat());
                case 'd' -> out.add(buf.getDouble());
                default -> throw new IllegalArgumentException("Unsupported format char: " + format.charAt(i));
            }
        }
        return List.copyOf(out);
    }
}
