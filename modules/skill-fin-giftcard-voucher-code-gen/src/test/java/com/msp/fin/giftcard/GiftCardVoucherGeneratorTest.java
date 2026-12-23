package com.msp.fin.giftcard;

import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GiftCardVoucherGeneratorTest {

    @Test
    void generatesValidDeterministicallySeededCode() {
        String code = GiftCardVoucherGenerator.generate("GIFT", 12, new Random(42L));
        assertTrue(code.startsWith("GIFT-"));
        assertTrue(GiftCardVoucherGenerator.isValid(code));
    }

    @Test
    void rejectsTamperedCheckCharacter() {
        String code = GiftCardVoucherGenerator.generate("", 8, new Random(7L));
        char last = code.charAt(code.length() - 1);
        char flipped = (last == 'A') ? 'B' : 'A';
        String tampered = code.substring(0, code.length() - 1) + flipped;
        assertFalse(GiftCardVoucherGenerator.isValid(tampered));
    }

    @Test
    void rejectsTooShortBodyLength() {
        assertThrows(IllegalArgumentException.class, () -> GiftCardVoucherGenerator.generate("GC", 3, new Random(1L)));
        assertFalse(GiftCardVoucherGenerator.isValid(""));
    }
}
