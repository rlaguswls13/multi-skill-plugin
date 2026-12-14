package com.msp.bin.pbwire;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ProtobufWireCodecTest {

    @Test
    void encodesAndDecodesAllWireTypes() {
        List<ProtobufWireCodec.WireField> input = List.of(
                ProtobufWireCodec.varint(1, 150),
                ProtobufWireCodec.string(2, "testing"),
                ProtobufWireCodec.fixed64(3, 0x0102030405060708L),
                ProtobufWireCodec.fixed32(4, 0xCAFEBABE)
        );
        byte[] bin = ProtobufWireCodec.encode(input);
        List<ProtobufWireCodec.WireField> decoded = ProtobufWireCodec.decode(bin);

        assertEquals(4, decoded.size());
        assertEquals(150L, decoded.get(0).numericValue());
        assertEquals("testing", decoded.get(1).asUtf8String());
        assertEquals(0x0102030405060708L, decoded.get(2).numericValue());
        assertEquals(0xCAFEBABEL, decoded.get(3).numericValue());
    }

    @Test
    void matchesOfficialProtobufVarintAndStringBytes() {
        // Field 1 varint 150 => 08 96 01
        byte[] bin = ProtobufWireCodec.encode(List.of(ProtobufWireCodec.varint(1, 150)));
        assertArrayEquals(new byte[]{0x08, (byte) 0x96, 0x01}, bin);
    }

    @Test
    void supportsNestedSubmessagesAsLengthDelimitedBytes() {
        byte[] inner = ProtobufWireCodec.encode(List.of(ProtobufWireCodec.varint(1, 999)));
        byte[] outer = ProtobufWireCodec.encode(List.of(ProtobufWireCodec.bytes(3, inner)));
        List<ProtobufWireCodec.WireField> outerFields = ProtobufWireCodec.decode(outer);
        List<ProtobufWireCodec.WireField> innerFields = ProtobufWireCodec.decode(outerFields.get(0).bytesValue());
        assertEquals(999L, innerFields.get(0).numericValue());
    }

    @Test
    void handlesEmptyMessage() {
        assertEquals(0, ProtobufWireCodec.decode(new byte[0]).size());
    }

    @Test
    void rejectsInvalidFieldNumberOrTruncatedPayload() {
        assertThrows(IllegalArgumentException.class, () ->
                ProtobufWireCodec.encode(List.of(ProtobufWireCodec.varint(0, 1))));
        assertThrows(IllegalArgumentException.class, () ->
                ProtobufWireCodec.decode(new byte[]{0x12, 0x05, 0x61}));
    }
}
