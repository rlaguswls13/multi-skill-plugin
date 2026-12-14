package com.msp.bin.smile;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class SmileBinaryJsonLiteTest {

    @Test
    void roundTripsMixedTypesWithSmileHeader() {
        Map<String, Object> input = new LinkedHashMap<>();
        input.put("name", "msp");
        input.put("count", -42L);
        input.put("active", true);
        input.put("empty", null);

        byte[] encoded = SmileBinaryJsonLite.encodeObject(input);
        assertEquals(0x3A, encoded[0] & 0xff);
        assertEquals(0x29, encoded[1] & 0xff);
        assertEquals(input, SmileBinaryJsonLite.decodeObject(encoded));
    }

    @Test
    void handlesEmptyMap() {
        assertEquals(Map.of(), SmileBinaryJsonLite.decodeObject(SmileBinaryJsonLite.encodeObject(Map.of())));
    }

    @Test
    void rejectsInvalidHeader() {
        assertThrows(IllegalArgumentException.class, () -> SmileBinaryJsonLite.decodeObject(new byte[]{1, 2, 3, 4, 5, 6}));
    }
}
