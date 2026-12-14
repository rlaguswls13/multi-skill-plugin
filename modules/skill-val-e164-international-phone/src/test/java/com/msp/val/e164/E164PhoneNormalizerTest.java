package com.msp.val.e164;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class E164PhoneNormalizerTest {

    @Test
    void normalizesKoreanAndInternationalNumbersToE164() {
        assertEquals("+821012345678", E164PhoneNormalizer.normalize("010-1234-5678", "82"));
        assertEquals("+14155552671", E164PhoneNormalizer.normalize("+1 (415) 555-2671", null));
        assertEquals("+81312345678", E164PhoneNormalizer.normalize("00 81 3-1234-5678", null));
    }

    @Test
    void extractsCountryCallingCode() {
        var parsed = E164PhoneNormalizer.parse("+821012345678").orElseThrow();
        assertEquals("82", parsed.countryCallingCode());
        assertEquals("1012345678", parsed.nationalNumber());
    }

    @Test
    void rejectsTooLongOrMalformedNumbers() {
        assertFalse(E164PhoneNormalizer.isValidE164("+0123456789"));
        assertFalse(E164PhoneNormalizer.isValidE164("+1234567890123456"));
        assertThrows(IllegalArgumentException.class, () -> E164PhoneNormalizer.normalize("123", "82"));
    }
}
