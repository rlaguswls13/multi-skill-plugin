package com.msp.bin.structpack;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class EndianStructPackerTest {

    @Test
    void packsAndUnpacksBigEndianStruct() {
        byte[] bytes = EndianStructPacker.pack(">BHI", 250, 65000, 3_000_000_000L);
        assertEquals(7, bytes.length);
        var vals = EndianStructPacker.unpack(">BHI", bytes);
        assertEquals(250, vals.get(0).intValue());
        assertEquals(65000, vals.get(1).intValue());
        assertEquals(3_000_000_000L, vals.get(2).longValue());
    }

    @Test
    void packsLittleEndianFloatsAndLongs() {
        byte[] bytes = EndianStructPacker.pack("<qd", -123456789L, 3.14159);
        var vals = EndianStructPacker.unpack("<qd", bytes);
        assertEquals(-123456789L, vals.get(0).longValue());
        assertEquals(3.14159, vals.get(1).doubleValue(), 1e-9);
    }

    @Test
    void rejectsInvalidFormatOrLengthMismatch() {
        assertThrows(IllegalArgumentException.class, () -> EndianStructPacker.calcSize(">Z"));
        assertThrows(IllegalArgumentException.class, () -> EndianStructPacker.unpack(">H", new byte[]{1}));
    }
}
