package com.msp.time.sntp;

import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

class SntpPacketCodecTest {

    @Test
    void encodesAndDecodes48ByteClientRequest() {
        Instant tx = Instant.parse("2026-12-15T12:00:00.500Z");
        byte[] raw = SntpPacketCodec.encodeClientRequest(tx);
        assertEquals(48, raw.length);
        var decoded = SntpPacketCodec.decode(raw);
        assertEquals(4, decoded.version());
        assertEquals(3, decoded.mode());
        assertEquals(tx.toEpochMilli(), decoded.transmitTimestamp().toEpochMilli(), 1);
    }

    @Test
    void computesSymmetricClockOffset() {
        Instant t1 = Instant.ofEpochMilli(1000);
        Instant t2 = Instant.ofEpochMilli(1150);
        Instant t3 = Instant.ofEpochMilli(1160);
        Instant t4 = Instant.ofEpochMilli(1110);
        assertEquals(100L, SntpPacketCodec.computeClockOffsetMillis(t1, t2, t3, t4));
    }

    @Test
    void rejectsShortPacket() {
        assertThrows(IllegalArgumentException.class, () -> SntpPacketCodec.decode(new byte[16]));
    }
}
