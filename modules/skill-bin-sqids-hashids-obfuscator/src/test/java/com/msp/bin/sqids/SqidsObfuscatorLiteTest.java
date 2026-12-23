package com.msp.bin.sqids;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SqidsObfuscatorLiteTest {

    @Test
    void roundTripsSingleAndMultipleIds() {
        var sqids = SqidsObfuscatorLite.defaultObfuscator();
        String enc1 = sqids.encode(123456L);
        assertEquals(List.of(123456L), sqids.decode(enc1));

        String encMulti = sqids.encode(0L, 42L, 9999999L);
        assertEquals(List.of(0L, 42L, 9999999L), sqids.decode(encMulti));
    }

    @Test
    void honorsMinLengthPaddingAndDecodesCleanly() {
        var sqids = new SqidsObfuscatorLite(SqidsObfuscatorLite.DEFAULT_ALPHABET, 8);
        String enc = sqids.encode(7L);
        assertTrue(enc.length() >= 8);
        assertEquals(List.of(7L), sqids.decode(enc));
    }

    @Test
    void rejectsNegativeNumbersAndDuplicateAlphabet() {
        var sqids = SqidsObfuscatorLite.defaultObfuscator();
        assertThrows(IllegalArgumentException.class, () -> sqids.encode(-1L));
        assertThrows(IllegalArgumentException.class, () -> new SqidsObfuscatorLite("aabbccdd", 0));
    }
}
