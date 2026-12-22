package com.msp.crypto.fpe;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

class FormatPreservingFeistelTest {

    private final FormatPreservingFeistel fpe = new FormatPreservingFeistel(
            "0123456789abcdef0123456789abcdef".getBytes(StandardCharsets.UTF_8));

    @Test
    void encryptsAndDecrypts16DigitCardNumberPreservingFormat() {
        String pan = "4111111111111234";
        String enc = fpe.encryptDigits(pan, "tenant-a");
        assertEquals(pan.length(), enc.length());
        assertTrue(enc.matches("\\d{16}"));
        assertNotEquals(pan, enc);
        assertEquals(pan, fpe.decryptDigits(enc, "tenant-a"));
    }

    @Test
    void differentTweakProducesDifferentCiphertextAndWorksWithOddLengthAlphabet() {
        String code = "AB129XY";
        String c1 = fpe.encrypt(code, FormatPreservingFeistel.ALPHANUMERIC_UPPER, "tweak-1");
        String c2 = fpe.encrypt(code, FormatPreservingFeistel.ALPHANUMERIC_UPPER, "tweak-2");
        assertEquals(code.length(), c1.length());
        assertNotEquals(c1, c2);
        assertEquals(code, fpe.decrypt(c1, FormatPreservingFeistel.ALPHANUMERIC_UPPER, "tweak-1"));
        assertEquals(code, fpe.decrypt(c2, FormatPreservingFeistel.ALPHANUMERIC_UPPER, "tweak-2"));
    }

    @Test
    void rejectsInvalidKeyOrAlphabetCharacter() {
        assertThrows(IllegalArgumentException.class, () -> new FormatPreservingFeistel(new byte[8]));
        assertThrows(IllegalArgumentException.class, () -> fpe.encryptDigits("1234ABCD", "t"));
        assertThrows(IllegalArgumentException.class, () -> fpe.encryptDigits("1", "t"));
    }
}
