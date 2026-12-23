package com.msp.fin.krwordamt;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class KoreanCurrencyWordConverterTest {

    @Test
    void convertsAmountsToFormalKoreanCheckText() {
        assertEquals("일금 일백이십만원정", KoreanCurrencyWordConverter.toFormalCheckText(1_200_000L));
        assertEquals("일금 일억이천삼백사십오만육천칠백팔십구원정",
                KoreanCurrencyWordConverter.toFormalCheckText(123_456_789L));
    }

    @Test
    void handlesZeroAmount() {
        assertEquals("영", KoreanCurrencyWordConverter.toKoreanWords(0L));
        assertEquals("일금 영원정", KoreanCurrencyWordConverter.toFormalCheckText(0L));
    }

    @Test
    void rejectsNegativeAmount() {
        assertThrows(IllegalArgumentException.class, () -> KoreanCurrencyWordConverter.toKoreanWords(-1L));
    }
}
