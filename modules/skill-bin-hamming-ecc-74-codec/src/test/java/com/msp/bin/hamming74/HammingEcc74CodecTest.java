package com.msp.bin.hamming74;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

class HammingEcc74CodecTest {

    @Test
    void correctsAnySingleBitFlipInHamming74() {
        for (int nib = 0; nib < 16; nib++) {
            int enc = HammingEcc74Codec.encode74(nib);
            for (int bit = 0; bit < 7; bit++) {
                var res = HammingEcc74Codec.decode74(enc ^ (1 << bit));
                assertEquals(nib, res.nibble());
                assertTrue(res.corrected());
            }
        }
    }

    @Test
    void secdedDetectsDoubleBitErrorAndCorrectsSingleBitInBytes() {
        byte[] msg = "ECC-OK".getBytes(StandardCharsets.UTF_8);
        byte[] enc = HammingEcc74Codec.encodeBytesSecded(msg);
        enc[0] ^= 0x04; // flip 1 bit
        enc[3] ^= 0x20; // flip 1 bit
        assertArrayEquals(msg, HammingEcc74Codec.decodeBytesSecded(enc));

        int c8 = HammingEcc74Codec.encodeSecded84(0xA);
        var doubleErr = HammingEcc74Codec.decodeSecded84(c8 ^ 0x14); // 2 bits flipped
        assertTrue(doubleErr.doubleErrorDetected());
    }

    @Test
    void rejectsOddLengthEncodedArray() {
        assertThrows(IllegalArgumentException.class, () -> HammingEcc74Codec.decodeBytesSecded(new byte[3]));
    }
}
