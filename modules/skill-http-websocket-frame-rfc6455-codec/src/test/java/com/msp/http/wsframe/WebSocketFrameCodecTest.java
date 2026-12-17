package com.msp.http.wsframe;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

class WebSocketFrameCodecTest {

    @Test
    void encodesAndDecodesUnmaskedTextFrame() {
        var frame = new WebSocketFrameCodec.WebSocketFrame(
                true, WebSocketFrameCodec.OPCODE_TEXT, false, null, "Hello".getBytes(StandardCharsets.UTF_8));
        byte[] encoded = WebSocketFrameCodec.encode(frame);
        assertArrayEquals(new byte[]{(byte) 0x81, 0x05, 'H', 'e', 'l', 'l', 'o'}, encoded);

        var decoded = WebSocketFrameCodec.decode(encoded);
        assertTrue(decoded.fin());
        assertEquals(WebSocketFrameCodec.OPCODE_TEXT, decoded.opcode());
        assertFalse(decoded.masked());
        assertEquals("Hello", decoded.payloadAsUtf8());
    }

    @Test
    void roundTripsMaskedExtended16BitPayload() {
        byte[] data = new byte[300];
        for (int i = 0; i < data.length; i++) data[i] = (byte) (i & 0xFF);
        byte[] mask = new byte[]{0x37, (byte) 0xfa, 0x21, 0x3d};

        var frame = new WebSocketFrameCodec.WebSocketFrame(
                true, WebSocketFrameCodec.OPCODE_BINARY, true, mask, data);
        byte[] encoded = WebSocketFrameCodec.encode(frame);
        var decoded = WebSocketFrameCodec.decode(encoded);

        assertTrue(decoded.masked());
        assertArrayEquals(data, decoded.payload());
    }

    @Test
    void rejectsTruncatedFrames() {
        assertThrows(IllegalArgumentException.class, () -> WebSocketFrameCodec.decode(new byte[]{(byte) 0x81}));
        assertThrows(IllegalArgumentException.class, () -> WebSocketFrameCodec.decode(new byte[]{(byte) 0x81, 0x05, 'H'}));
    }
}
