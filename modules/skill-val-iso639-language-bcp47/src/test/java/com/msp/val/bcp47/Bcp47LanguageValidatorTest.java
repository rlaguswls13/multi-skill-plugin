package com.msp.val.bcp47;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class Bcp47LanguageValidatorTest {

    @Test
    void parsesAndCanonicalizesBcp47Tags() {
        var ko = Bcp47LanguageValidator.parse("KO_kr").orElseThrow();
        assertEquals("ko-KR", ko.canonicalTag());
        assertEquals("ko", ko.language());
        assertEquals("KR", ko.region());

        var zh = Bcp47LanguageValidator.parse("zh-hans-cn").orElseThrow();
        assertEquals("zh-Hans-CN", zh.canonicalTag());
        assertEquals("Hans", zh.script());
    }

    @Test
    void rejectsMalformedOrUnknownLanguageTags() {
        assertFalse(Bcp47LanguageValidator.isValid("zz-ZZ"));
        assertFalse(Bcp47LanguageValidator.isValid("123-456"));
        assertFalse(Bcp47LanguageValidator.isValid(""));
    }

    @Test
    void acceptsBareIso639LanguageCode() {
        assertTrue(Bcp47LanguageValidator.isValid("en"));
        assertTrue(Bcp47LanguageValidator.isValid("ja"));
    }
}
