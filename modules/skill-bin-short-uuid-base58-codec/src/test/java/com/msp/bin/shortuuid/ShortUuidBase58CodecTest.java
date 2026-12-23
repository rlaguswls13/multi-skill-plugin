package com.msp.bin.shortuuid;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class ShortUuidBase58CodecTest {

    @Test
    void roundTripsStandardUuid() {
        UUID id = UUID.fromString("550e8400-e29b-41d4-a716-446655440000");
        String encoded = ShortUuidBase58Codec.encode(id);
        assertTrue(encoded.length() <= 22);
        assertEquals(id, ShortUuidBase58Codec.decode(encoded));
    }

    @Test
    void preservesLeadingZeroBytes() {
        UUID nil = new UUID(0L, 0L);
        String enc = ShortUuidBase58Codec.encode(nil);
        assertEquals("1".repeat(16), enc);
        assertEquals(nil, ShortUuidBase58Codec.decode(enc));
    }

    @Test
    void rejectsInvalidBase58Character() {
        assertThrows(IllegalArgumentException.class, () -> ShortUuidBase58Codec.decode("0OIl"));
    }
}
