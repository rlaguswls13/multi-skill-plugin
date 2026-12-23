package com.msp.bin.packedbcd;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

class PackedBcdComp3CodecTest {

    @Test
    void encodesAndDecodesPositiveComp3Decimal() {
        byte[] packed = PackedBcdComp3Codec.encode("12345", false);
        assertArrayEquals(new byte[]{0x12, 0x34, 0x5C}, packed);
        assertEquals(new BigDecimal("123.45"), PackedBcdComp3Codec.decode(packed, 2));
    }

    @Test
    void encodesAndDecodesNegativeComp3Decimal() {
        byte[] packed = PackedBcdComp3Codec.encode("9876", true);
        assertEquals(new BigDecimal("-98.76"), PackedBcdComp3Codec.decode(packed, 2));
    }

    @Test
    void rejectsInvalidSignNibble() {
        assertThrows(IllegalArgumentException.class,
                () -> PackedBcdComp3Codec.decode(new byte[]{0x12, 0x3A}, 0));
    }
}
