package com.msp.bin.ksuidnano;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class KsuidNanoIdCodecTest {

    @Test
    void generatesAndDecodesTimeSortableKsuid() {
        Instant t1 = Instant.parse("2026-12-01T00:00:00Z");
        Instant t2 = t1.plusSeconds(10);
        String k1 = KsuidNanoIdCodec.generateKsuid(t1, new Random(1));
        String k2 = KsuidNanoIdCodec.generateKsuid(t2, new Random(2));

        assertEquals(27, k1.length());
        assertTrue(k1.compareTo(k2) < 0);
        assertEquals(t1, KsuidNanoIdCodec.decodeKsuid(k1).timestamp());
        assertEquals(16, KsuidNanoIdCodec.decodeKsuid(k1).payload16().length);
    }

    @Test
    void generatesUrlSafeNanoIdOfRequestedLength() {
        String id = KsuidNanoIdCodec.generateNanoId(21, new Random(7));
        assertEquals(21, id.length());
        assertTrue(id.matches("[0-9A-Za-z_-]{21}"));
    }

    @Test
    void rejectsInvalidKsuidAndNanoIdLength() {
        assertThrows(IllegalArgumentException.class, () -> KsuidNanoIdCodec.decodeKsuid("short"));
        assertThrows(IllegalArgumentException.class, () -> KsuidNanoIdCodec.generateNanoId(0, new Random(1)));
    }
}
