package com.msp.bin.bitstream;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class BitStreamCodecTest {

    @Test
    void packsAndUnpacksArbitraryBitWidthFields() {
        var writer = new BitStreamCodec.BitWriter();
        writer.writeBits(0b101, 3);
        writer.writeBits(42, 7);
        writer.writeBits(0xCAFE, 16);
        writer.writeBits(1, 1);

        byte[] packed = writer.toByteArray();
        assertEquals(4, packed.length); // 27 bits -> 4 bytes

        var reader = new BitStreamCodec.BitReader(packed);
        assertEquals(0b101L, reader.readBits(3));
        assertEquals(42L, reader.readBits(7));
        assertEquals(0xCAFEL, reader.readBits(16));
        assertEquals(1L, reader.readBits(1));
        assertEquals(5, reader.remainingBits());
    }

    @Test
    void supportsFull64BitValues() {
        var writer = new BitStreamCodec.BitWriter();
        long v = 0x123456789ABCDEF0L;
        writer.writeBits(v, 64);
        var reader = new BitStreamCodec.BitReader(writer.toByteArray());
        assertEquals(v, reader.readBits(64));
    }

    @Test
    void rejectsOutOfRangeBitCountsAndOverflowReads() {
        var w = new BitStreamCodec.BitWriter();
        assertThrows(IllegalArgumentException.class, () -> w.writeBits(1, 0));
        var r = new BitStreamCodec.BitReader(new byte[]{0x01});
        assertThrows(IllegalArgumentException.class, () -> r.readBits(9));
    }
}
