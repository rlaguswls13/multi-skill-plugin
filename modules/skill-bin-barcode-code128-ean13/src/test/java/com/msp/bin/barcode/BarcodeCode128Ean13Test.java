package com.msp.bin.barcode;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class BarcodeCode128Ean13Test {

    @Test
    void computesEan13CheckDigitAnd95ModulePattern() {
        assertEquals(1, BarcodeCode128Ean13.computeEan13CheckDigit("400638133393"));
        String bits = BarcodeCode128Ean13.encodeEan13("4006381333931");
        assertEquals(95, bits.length());
        assertTrue(bits.startsWith("101"));
        assertTrue(bits.endsWith("101"));
    }

    @Test
    void encodesCode128BAndRendersSvg() {
        String bits = BarcodeCode128Ean13.encodeCode128B("MSP-2026");
        // Start(11) + 8*11 + Check(11) + Stop(13) = 123
        assertEquals(123, bits.length());
        String svg = BarcodeCode128Ean13.toSvg(bits, 2, 60);
        assertTrue(svg.startsWith("<svg"));
        assertTrue(svg.contains("fill=\"#000\""));
    }

    @Test
    void rejectsInvalidEan13CheckDigitOrUnsupportedAscii() {
        assertThrows(IllegalArgumentException.class, () -> BarcodeCode128Ean13.encodeEan13("4006381333930"));
        assertThrows(IllegalArgumentException.class, () -> BarcodeCode128Ean13.encodeCode128B("한글"));
    }
}
