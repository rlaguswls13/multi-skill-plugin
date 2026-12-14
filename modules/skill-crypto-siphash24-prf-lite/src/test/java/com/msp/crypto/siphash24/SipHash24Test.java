package com.msp.crypto.siphash24;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SipHash24Test {

    private static byte[] standardKey() {
        byte[] k = new byte[16];
        for (int i = 0; i < 16; i++) k[i] = (byte) i;
        return k;
    }

    @Test
    void matchesOfficialReferenceVectors() {
        // Official Aumasson/Bernstein SipHash-2-4 test vectors (key = 00..0f)
        SipHash24 sip = new SipHash24(standardKey());
        // 0-byte message: 31 0e 0e dd 47 db 6f 72 (LE) -> 0x726fdb47dd0e0e31L
        assertEquals(0x726fdb47dd0e0e31L, sip.hash(new byte[0]));

        // 15-byte message: 00 01 .. 0e -> official SipHash-2-4 value 0xa129ca6149be45e5L
        byte[] msg15 = new byte[15];
        for (int i = 0; i < 15; i++) msg15[i] = (byte) i;
        assertEquals(0xa129ca6149be45e5L, sip.hash(msg15));
    }

    @Test
    void differentKeysProduceDifferentHashes() {
        byte[] k1 = standardKey();
        byte[] k2 = standardKey();
        k2[0] = 99;
        assertNotEquals(SipHash24.hash(k1, "hello".getBytes()), SipHash24.hash(k2, "hello".getBytes()));
    }

    @Test
    void supportsUtf8HexAndRejectsInvalidKeyLength() {
        SipHash24 sip = new SipHash24(standardKey());
        assertEquals(16, sip.hashHex("abc".getBytes()).length());
        assertEquals(sip.hash("abc".getBytes()), sip.hash("abc"));
        assertThrows(IllegalArgumentException.class, () -> new SipHash24(new byte[15]));
    }
}
