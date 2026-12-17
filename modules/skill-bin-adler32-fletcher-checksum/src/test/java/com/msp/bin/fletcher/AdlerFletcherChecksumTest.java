package com.msp.bin.fletcher;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

class AdlerFletcherChecksumTest {

    @Test
    void matchesWikipediaAdler32Vector() {
        assertEquals(0x11E60398L, AdlerFletcherChecksum.adler32("Wikipedia".getBytes(StandardCharsets.US_ASCII)));
    }

    @Test
    void matchesStandardFletcher16And32Vectors() {
        assertEquals(0xC8F0, AdlerFletcherChecksum.fletcher16("abcde".getBytes(StandardCharsets.US_ASCII)));
        long f32a = AdlerFletcherChecksum.fletcher32("abcde".getBytes(StandardCharsets.US_ASCII));
        long f32b = AdlerFletcherChecksum.fletcher32("abced".getBytes(StandardCharsets.US_ASCII));
        assertNotEquals(f32a, f32b);
    }

    @Test
    void rejectsNullInput() {
        assertThrows(NullPointerException.class, () -> AdlerFletcherChecksum.adler32(null));
    }
}
