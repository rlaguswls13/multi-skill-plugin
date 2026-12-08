package com.msp.bin.uuidv7;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class UuidV7V8CodecTest {

    @Test
    void generatesValidRfc9562UuidV7WithCurrentTimestamp() {
        long before = System.currentTimeMillis();
        UUID id = UuidV7V8Codec.generateV7();
        long after = System.currentTimeMillis();

        assertTrue(UuidV7V8Codec.isV7(id));
        assertEquals(7, id.version());
        assertEquals(2, id.variant());

        long extracted = UuidV7V8Codec.extractTimestampMillis(id);
        assertTrue(extracted >= before && extracted <= after + 10,
                "Extracted timestamp " + extracted + " outside [" + before + ", " + after + "]");
        assertEquals(Instant.ofEpochMilli(extracted), UuidV7V8Codec.extractInstant(id));
    }

    @Test
    void generatesStrictlyMonotonicIdsUnderBurstLoad() {
        int count = 5_000;
        UUID prev = UuidV7V8Codec.generateV7();
        String prevStr = prev.toString();

        for (int i = 1; i < count; i++) {
            UUID current = UuidV7V8Codec.generateV7();
            String currentStr = current.toString();
            assertTrue(currentStr.compareTo(prevStr) > 0,
                    "UUIDv7 must be strictly lexicographically monotonic at index " + i
                            + ": prev=" + prevStr + ", curr=" + currentStr);
            prevStr = currentStr;
        }
    }

    @Test
    void roundTripsExplicitTimestampsIncluding48BitBoundaries() {
        long[] timestamps = {0L, 1_700_000_000_000L, 1_733_670_000_123L, 0xFFFF_FFFF_FFFFL};
        for (long ts : timestamps) {
            UUID id = UuidV7V8Codec.generateV7(ts);
            assertTrue(UuidV7V8Codec.isV7(id));
            assertEquals(ts, UuidV7V8Codec.extractTimestampMillis(id));
        }
    }

    @Test
    void buildsCustomRfc9562UuidV8FromFieldsAndRawBytes() {
        long customA = 0x1234_5678_9ABCL;
        int customB = 0xDEF;
        long customC = 0x1A2B_3C4D_5E6F_7788L;

        UUID v8 = UuidV7V8Codec.buildV8(customA, customB, customC);
        assertTrue(UuidV7V8Codec.isV8(v8));
        assertEquals(8, v8.version());
        assertEquals(2, v8.variant());
        assertEquals(customA, v8.getMostSignificantBits() >>> 16);
        assertEquals(customB, (int) (v8.getMostSignificantBits() & 0xFFFL));
        assertEquals(customC, v8.getLeastSignificantBits() & 0x3FFF_FFFF_FFFF_FFFFL);

        byte[] raw = new byte[16];
        for (int i = 0; i < 16; i++) {
            raw[i] = (byte) (i * 17);
        }
        UUID fromBytesV8 = UuidV7V8Codec.buildV8FromBytes(raw);
        assertTrue(UuidV7V8Codec.isV8(fromBytesV8));
        assertEquals(8, fromBytesV8.version());
        assertEquals(2, fromBytesV8.variant());
    }

    @Test
    void serializesAndDeserializes16ByteBigEndianBinary() {
        UUID original = UuidV7V8Codec.generateV7();
        byte[] bin = UuidV7V8Codec.toBytes(original);
        assertEquals(16, bin.length);
        assertEquals(original, UuidV7V8Codec.fromBytes(bin));
    }

    @Test
    void rejectsInvalidVersionsTimestampsAndByteLengths() {
        UUID v4 = UUID.randomUUID();
        assertFalse(UuidV7V8Codec.isV7(v4));
        assertThrows(IllegalArgumentException.class, () -> UuidV7V8Codec.extractTimestampMillis(v4));

        assertThrows(IllegalArgumentException.class, () -> UuidV7V8Codec.generateV7(-1L));
        assertThrows(IllegalArgumentException.class, () -> UuidV7V8Codec.generateV7(1L << 48));
        assertThrows(IllegalArgumentException.class, () -> UuidV7V8Codec.buildV8(0L, 0x1000, 0L));
        assertThrows(IllegalArgumentException.class, () -> UuidV7V8Codec.buildV8FromBytes(new byte[15]));
        assertThrows(IllegalArgumentException.class, () -> UuidV7V8Codec.fromBytes(new byte[8]));
    }
}
