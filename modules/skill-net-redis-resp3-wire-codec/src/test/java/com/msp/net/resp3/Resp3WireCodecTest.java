package com.msp.net.resp3;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class Resp3WireCodecTest {

    @Test
    void encodesAndDecodesRedisCommandArray() {
        byte[] wire = Resp3WireCodec.encodeCommand("SET", "mykey", "hello");
        var decoded = Resp3WireCodec.decode(wire);
        assertInstanceOf(Resp3WireCodec.RespArray.class, decoded);
        var arr = (Resp3WireCodec.RespArray) decoded;
        assertEquals(3, arr.elements().size());
        assertEquals(new Resp3WireCodec.BulkString("SET"), arr.elements().get(0));
    }

    @Test
    void roundTripsResp3MapBoolDoubleAndNull() {
        var map = new Resp3WireCodec.RespMap(Map.of(
                new Resp3WireCodec.SimpleString("ok"), new Resp3WireCodec.RespBool(true),
                new Resp3WireCodec.SimpleString("score"), new Resp3WireCodec.RespDouble(98.5),
                new Resp3WireCodec.SimpleString("empty"), new Resp3WireCodec.RespNull()
        ));
        var decoded = Resp3WireCodec.decode(Resp3WireCodec.encode(map));
        assertEquals(map, decoded);
    }

    @Test
    void rejectsUnknownPrefix() {
        assertThrows(IllegalArgumentException.class, () -> Resp3WireCodec.decode("?bad\r\n".getBytes()));
    }
}
