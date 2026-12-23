package com.msp.crypto.pgparmor;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class PgpArmorBlockParserTest {

    @Test
    void encodesAndParsesPgpArmorWithValidCrc24() {
        byte[] data = "hello-openpgp-armor".getBytes(StandardCharsets.UTF_8);
        String armored = PgpArmorBlockParser.encode("PGP MESSAGE", Map.of("Version", "MSP-2.0"), data, true);
        var block = PgpArmorBlockParser.parse(armored);
        assertEquals("PGP MESSAGE", block.label());
        assertEquals("MSP-2.0", block.headers().get("Version"));
        assertArrayEquals(data, block.payload());
        assertNotNull(block.crc24());
        assertTrue(block.crcValid());
    }

    @Test
    void detectsCorruptedCrc24Checksum() {
        byte[] data = "integrity-check".getBytes(StandardCharsets.UTF_8);
        String armored = PgpArmorBlockParser.encode("PGP SIGNATURE", Map.of(), data, true);
        String tampered = armored.replaceFirst("=.+", "=AAAA");
        var block = PgpArmorBlockParser.parse(tampered);
        assertFalse(block.crcValid());
    }

    @Test
    void computesRfc4880Crc24AndRejectsMalformedBlock() {
        assertEquals(0xB704CE, PgpArmorBlockParser.computeCrc24(new byte[0]));
        assertThrows(IllegalArgumentException.class, () -> PgpArmorBlockParser.parse("not armor"));
    }
}
