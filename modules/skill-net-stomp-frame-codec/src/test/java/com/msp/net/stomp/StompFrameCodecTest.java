package com.msp.net.stomp;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class StompFrameCodecTest {

    @Test
    void roundTripsSendFrameWithEscapedHeaders() {
        var frame = new StompFrameCodec.StompFrame(
                "SEND",
                Map.of("destination", "/queue/orders:v1", "content-type", "application/json"),
                "{\"id\":42}");
        byte[] wire = StompFrameCodec.encode(frame);
        var decoded = StompFrameCodec.decode(wire);
        assertEquals("SEND", decoded.command());
        assertEquals("/queue/orders:v1", decoded.headers().get("destination"));
        assertEquals("{\"id\":42}", decoded.body());
    }

    @Test
    void supportsEmptyBodyConnectFrame() {
        var frame = new StompFrameCodec.StompFrame("CONNECT", Map.of("accept-version", "1.2"), "");
        var decoded = StompFrameCodec.decode(StompFrameCodec.encode(frame));
        assertEquals("CONNECT", decoded.command());
        assertEquals("", decoded.body());
    }

    @Test
    void rejectsFrameWithoutNullTerminator() {
        assertThrows(IllegalArgumentException.class, () -> StompFrameCodec.decode("SEND\n\nhi".getBytes()));
    }
}
