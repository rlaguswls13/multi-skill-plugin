package com.msp.fin.krbank;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class KoreanBankCodeRegistryTest {

    @Test
    void looksUpMajorKoreanBanksByThreeDigitOrTwoDigitCode() {
        var kb = KoreanBankCodeRegistry.findByCode("004").orElseThrow();
        assertEquals("국민은행", kb.koreanName());
        assertEquals("CZNBKRSE", kb.swiftBic());
        assertEquals(kb, KoreanBankCodeRegistry.findByCode("04").orElseThrow());
        assertTrue(KoreanBankCodeRegistry.isValidCode("088"));
        assertFalse(KoreanBankCodeRegistry.isValidCode("999"));
    }

    @Test
    void searchesByKoreanOrEnglishName() {
        assertEquals("090", KoreanBankCodeRegistry.findByName("카카오").orElseThrow().code());
        assertEquals("088", KoreanBankCodeRegistry.findByName("Shinhan").orElseThrow().code());
    }

    @Test
    void listsInternetOnlyBanks() {
        var internet = KoreanBankCodeRegistry.internetBanks();
        assertEquals(3, internet.size());
        assertTrue(internet.stream().anyMatch(b -> b.code().equals("092")));
    }
}
