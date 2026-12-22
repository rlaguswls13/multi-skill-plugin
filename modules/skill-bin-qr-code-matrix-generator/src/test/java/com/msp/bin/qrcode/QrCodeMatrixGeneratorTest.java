package com.msp.bin.qrcode;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class QrCodeMatrixGeneratorTest {

    @Test
    void generatesVersion1MatrixWithFinderPatterns() {
        var qr = QrCodeMatrixGenerator.generate("HELLO QR");
        assertEquals(1, qr.version());
        assertEquals(21, qr.size());
        // Top-left finder corners
        assertTrue(qr.modules()[0][0]);
        assertTrue(qr.modules()[3][3]);
        assertFalse(qr.modules()[1][1]);
    }

    @Test
    void scalesToHigherVersionAndExportsSvgAndAscii() {
        var qr = QrCodeMatrixGenerator.generate("https://github.com/rlaguswls13/multi-skill-plugin");
        assertTrue(qr.version() >= 3);
        String svg = qr.toSvg(4, 2);
        assertTrue(svg.startsWith("<svg"));
        assertTrue(svg.contains("<rect"));
        assertFalse(qr.toAscii().isBlank());
    }

    @Test
    void rejectsOversizedPayload() {
        assertThrows(IllegalArgumentException.class, () -> QrCodeMatrixGenerator.generate("A".repeat(100)));
    }
}
