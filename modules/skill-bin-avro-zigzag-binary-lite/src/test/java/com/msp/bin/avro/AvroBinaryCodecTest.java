package com.msp.bin.avro;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AvroBinaryCodecTest {

    @Test
    void matchesAvroZigZagSpecForSignedIntegers() {
        byte[] bin = AvroBinaryCodec.encoder()
                .writeInt(0).writeInt(-1).writeInt(1).writeInt(-2).writeInt(64).toByteArray();
        assertArrayEquals(new byte[]{0x00, 0x01, 0x02, 0x03, (byte) 0x80, 0x01}, bin);
    }

    @Test
    void roundTripsAllAvroPrimitiveTypes() {
        byte[] bin = AvroBinaryCodec.encoder()
                .writeBoolean(true)
                .writeInt(-12345)
                .writeLong(9_876_543_210L)
                .writeFloat(3.5f)
                .writeDouble(-99.125)
                .writeString("avro-한글")
                .writeBytes(new byte[]{1, 2, 3})
                .toByteArray();

        var dec = AvroBinaryCodec.decoder(bin);
        assertTrue(dec.readBoolean());
        assertEquals(-12345, dec.readInt());
        assertEquals(9_876_543_210L, dec.readLong());
        assertEquals(3.5f, dec.readFloat(), 1e-6f);
        assertEquals(-99.125, dec.readDouble(), 1e-9);
        assertEquals("avro-한글", dec.readString());
        assertArrayEquals(new byte[]{1, 2, 3}, dec.readBytes());
        assertEquals(0, dec.remaining());
    }

    @Test
    void handlesLongMinAndMaxBoundaryValues() {
        byte[] bin = AvroBinaryCodec.encoder()
                .writeLong(Long.MIN_VALUE)
                .writeLong(Long.MAX_VALUE)
                .toByteArray();
        var dec = AvroBinaryCodec.decoder(bin);
        assertEquals(Long.MIN_VALUE, dec.readLong());
        assertEquals(Long.MAX_VALUE, dec.readLong());
    }

    @Test
    void handlesEmptyStringAndBytes() {
        byte[] bin = AvroBinaryCodec.encoder().writeString("").writeBytes(new byte[0]).toByteArray();
        var dec = AvroBinaryCodec.decoder(bin);
        assertEquals("", dec.readString());
        assertEquals(0, dec.readBytes().length);
    }

    @Test
    void rejectsTruncatedAvroStream() {
        assertThrows(IllegalArgumentException.class, () -> AvroBinaryCodec.decoder(new byte[]{(byte) 0x80}).readLong());
        assertThrows(IllegalArgumentException.class, () -> AvroBinaryCodec.decoder(new byte[]{0x0A, 0x01}).readBytes());
    }
}
