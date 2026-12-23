package com.msp.bin.ebcdic;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class EbcdicCp037AsciiCodecTest {

    @Test
    void matchesKnownCp037HexForHello() {
        byte[] ebcdic = EbcdicCp037AsciiCodec.asciiToEbcdic("HELLO");
        assertArrayEquals(new byte[]{(byte) 0xC8, (byte) 0xC5, (byte) 0xD3, (byte) 0xD3, (byte) 0xD6}, ebcdic);
        assertEquals("HELLO", EbcdicCp037AsciiCodec.ebcdicToAscii(ebcdic));
    }

    @Test
    void roundTripsAlphanumericAndPunctuation() {
        String sample = "Mainframe Job #42: status=OK (100%) [v1.2]\n";
        byte[] encoded = EbcdicCp037AsciiCodec.asciiToEbcdic(sample);
        assertEquals(sample, EbcdicCp037AsciiCodec.ebcdicToAscii(encoded));
    }

    @Test
    void rejectsUnmappableNonAscii() {
        assertThrows(IllegalArgumentException.class, () -> EbcdicCp037AsciiCodec.asciiToEbcdic("한글"));
    }
}
