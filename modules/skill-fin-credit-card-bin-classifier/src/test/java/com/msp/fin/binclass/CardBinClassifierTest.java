package com.msp.fin.binclass;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CardBinClassifierTest {

    @Test
    void classifiesMajorCardNetworksAndValidatesLuhn() {
        var visa = CardBinClassifier.classify("4111-1111-1111-1111");
        assertEquals(CardBinClassifier.CardNetwork.VISA, visa.network());
        assertEquals("411111", visa.bin6());
        assertTrue(visa.luhnValid());

        assertEquals(CardBinClassifier.CardNetwork.MASTERCARD, CardBinClassifier.classify("5500000000000004").network());
        assertEquals(CardBinClassifier.CardNetwork.MASTERCARD, CardBinClassifier.classify("222100").network());
        assertEquals(CardBinClassifier.CardNetwork.AMEX, CardBinClassifier.classify("378282246310005").network());
        assertEquals(CardBinClassifier.CardNetwork.JCB, CardBinClassifier.classify("353011").network());
    }

    @Test
    void detectsInvalidLuhnChecksum() {
        assertFalse(CardBinClassifier.classify("4111111111111112").luhnValid());
    }

    @Test
    void rejectsShortOrNonNumericInput() {
        assertThrows(IllegalArgumentException.class, () -> CardBinClassifier.classify("12345"));
    }
}
