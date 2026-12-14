package com.msp.time.sntp;

import java.time.Instant;
import java.util.Objects;

/**
 * Pure Java 21 RFC 4330 SNTP/NTP 48-byte binary packet encoder and decoder with
 * 1900-to-1970 NTP epoch offset conversion ({@code 2208988800L} seconds).
 */
public final class SntpPacketCodec {

    public static final int PACKET_SIZE = 48;
    private static final long NTP_TO_UNIX_OFFSET_SEC = 2_208_988_800L;

    public record SntpPacket(
            int leapIndicator,
            int version,
            int mode,
            int stratum,
            Instant originateTimestamp,
            Instant receiveTimestamp,
            Instant transmitTimestamp) {}

    private SntpPacketCodec() {}

    public static byte[] encodeClientRequest(Instant transmitTime) {
        Objects.requireNonNull(transmitTime, "transmitTime");
        byte[] buf = new byte[PACKET_SIZE];
        buf[0] = (byte) ((0 << 6) | (4 << 3) | 3); // LI=0, VN=4, Mode=3 (client)
        writeTimestamp(buf, 40, transmitTime);
        return buf;
    }

    public static byte[] encode(SntpPacket packet) {
        Objects.requireNonNull(packet, "packet");
        byte[] buf = new byte[PACKET_SIZE];
        buf[0] = (byte) (((packet.leapIndicator() & 0x03) << 6)
                | ((packet.version() & 0x07) << 3)
                | (packet.mode() & 0x07));
        buf[1] = (byte) (packet.stratum() & 0xff);
        if (packet.originateTimestamp() != null) writeTimestamp(buf, 24, packet.originateTimestamp());
        if (packet.receiveTimestamp() != null) writeTimestamp(buf, 32, packet.receiveTimestamp());
        if (packet.transmitTimestamp() != null) writeTimestamp(buf, 40, packet.transmitTimestamp());
        return buf;
    }

    public static SntpPacket decode(byte[] buf) {
        Objects.requireNonNull(buf, "buf");
        if (buf.length < PACKET_SIZE) {
            throw new IllegalArgumentException("SNTP packet must be at least 48 bytes, got " + buf.length);
        }
        int b0 = buf[0] & 0xff;
        int li = (b0 >> 6) & 0x03;
        int vn = (b0 >> 3) & 0x07;
        int mode = b0 & 0x07;
        int stratum = buf[1] & 0xff;
        return new SntpPacket(li, vn, mode, stratum,
                readTimestamp(buf, 24),
                readTimestamp(buf, 32),
                readTimestamp(buf, 40));
    }

    public static long computeClockOffsetMillis(Instant t1, Instant t2, Instant t3, Instant t4) {
        long d1 = t2.toEpochMilli() - t1.toEpochMilli();
        long d2 = t3.toEpochMilli() - t4.toEpochMilli();
        return (d1 + d2) / 2L;
    }

    private static void writeTimestamp(byte[] buf, int offset, Instant instant) {
        long ntpSec = instant.getEpochSecond() + NTP_TO_UNIX_OFFSET_SEC;
        long frac = ((long) instant.getNano() << 32) / 1_000_000_000L;
        writeUint32(buf, offset, ntpSec);
        writeUint32(buf, offset + 4, frac);
    }

    private static Instant readTimestamp(byte[] buf, int offset) {
        long ntpSec = readUint32(buf, offset);
        long frac = readUint32(buf, offset + 4);
        if (ntpSec == 0 && frac == 0) return Instant.EPOCH;
        long unixSec = ntpSec - NTP_TO_UNIX_OFFSET_SEC;
        long nanos = (frac * 1_000_000_000L) >>> 32;
        return Instant.ofEpochSecond(unixSec, nanos);
    }

    private static void writeUint32(byte[] buf, int off, long val) {
        buf[off] = (byte) ((val >>> 24) & 0xff);
        buf[off + 1] = (byte) ((val >>> 16) & 0xff);
        buf[off + 2] = (byte) ((val >>> 8) & 0xff);
        buf[off + 3] = (byte) (val & 0xff);
    }

    private static long readUint32(byte[] buf, int off) {
        return (((long) buf[off] & 0xff) << 24)
                | (((long) buf[off + 1] & 0xff) << 16)
                | (((long) buf[off + 2] & 0xff) << 8)
                | ((long) buf[off + 3] & 0xff);
    }
}
