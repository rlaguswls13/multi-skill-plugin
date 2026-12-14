package com.msp.bin.avro;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Objects;

/**
 * Lightweight Apache Avro binary primitive encoder &amp; decoder using ZigZag Varint encoding (Pure Java 21).
 */
public final class AvroBinaryCodec {

    public static final class Encoder {
        private final ByteArrayOutputStream out = new ByteArrayOutputStream();

        public Encoder writeBoolean(boolean v) {
            out.write(v ? 1 : 0);
            return this;
        }

        public Encoder writeInt(int v) {
            return writeLong(v);
        }

        public Encoder writeLong(long v) {
            long zz = (v << 1) ^ (v >> 63);
            while ((zz & ~0x7FL) != 0) {
                out.write((int) ((zz & 0x7F) | 0x80));
                zz >>>= 7;
            }
            out.write((int) zz);
            return this;
        }

        public Encoder writeFloat(float v) {
            int bits = Float.floatToRawIntBits(v);
            for (int i = 0; i < 4; i++) out.write((bits >>> (i * 8)) & 0xFF);
            return this;
        }

        public Encoder writeDouble(double v) {
            long bits = Double.doubleToRawLongBits(v);
            for (int i = 0; i < 8; i++) out.write((int) ((bits >>> (i * 8)) & 0xFF));
            return this;
        }

        public Encoder writeBytes(byte[] bytes) {
            Objects.requireNonNull(bytes, "bytes");
            writeLong(bytes.length);
            out.writeBytes(bytes);
            return this;
        }

        public Encoder writeString(String s) {
            Objects.requireNonNull(s, "s");
            return writeBytes(s.getBytes(StandardCharsets.UTF_8));
        }

        public byte[] toByteArray() {
            return out.toByteArray();
        }
    }

    public static final class Decoder {
        private final byte[] buf;
        private int pos = 0;

        public Decoder(byte[] buf) {
            this.buf = Objects.requireNonNull(buf, "buf");
        }

        public boolean readBoolean() {
            ensure(1);
            return buf[pos++] != 0;
        }

        public int readInt() {
            return (int) readLong();
        }

        public long readLong() {
            long zz = 0;
            int shift = 0;
            while (pos < buf.length) {
                int b = buf[pos++] & 0xFF;
                zz |= (long) (b & 0x7F) << shift;
                if ((b & 0x80) == 0) {
                    return (zz >>> 1) ^ -(zz & 1L);
                }
                shift += 7;
                if (shift >= 64) throw new IllegalArgumentException("Malformed Avro varint");
            }
            throw new IllegalArgumentException("Truncated Avro varint");
        }

        public float readFloat() {
            ensure(4);
            int bits = 0;
            for (int i = 0; i < 4; i++) bits |= (buf[pos++] & 0xFF) << (i * 8);
            return Float.intBitsToFloat(bits);
        }

        public double readDouble() {
            ensure(8);
            long bits = 0;
            for (int i = 0; i < 8; i++) bits |= ((long) (buf[pos++] & 0xFF)) << (i * 8);
            return Double.longBitsToDouble(bits);
        }

        public byte[] readBytes() {
            long len = readLong();
            if (len < 0 || len > buf.length - pos) throw new IllegalArgumentException("Invalid Avro bytes length: " + len);
            byte[] out = new byte[(int) len];
            System.arraycopy(buf, pos, out, 0, (int) len);
            pos += (int) len;
            return out;
        }

        public String readString() {
            return new String(readBytes(), StandardCharsets.UTF_8);
        }

        public int remaining() {
            return buf.length - pos;
        }

        private void ensure(int n) {
            if (pos + n > buf.length) throw new IllegalArgumentException("Unexpected EOF in Avro buffer");
        }
    }

    private AvroBinaryCodec() {
    }

    public static Encoder encoder() { return new Encoder(); }
    public static Decoder decoder(byte[] data) { return new Decoder(data); }
}
