package com.msp.bin.slip;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SlipFrameCodecTest {

    @Test
    void escapesAndRestoresSpecialEndAndEscBytes() {
        byte[] raw = {0x01, SlipFrameCodec.END, SlipFrameCodec.ESC, 0x02};
        byte[] encoded = SlipFrameCodec.encode(raw);
        assertEquals(SlipFrameCodec.END, encoded[0]);
        assertEquals(SlipFrameCodec.END, encoded[encoded.length - 1]);
        assertArrayEquals(raw, SlipFrameCodec.decode(encoded));
    }

    @Test
    void handlesEmptyPayload() {
        assertArrayEquals(new byte[0], SlipFrameCodec.decode(SlipFrameCodec.encode(new byte[0])));
    }

    @Test
    void rejectsInvalidEscapeSequence() {
        assertThrows(IllegalArgumentException.class, () -> SlipFrameCodec.decode(new byte[]{SlipFrameCodec.ESC, 0x01}));
        assertThrows(IllegalArgumentException.class, () -> SlipFrameCodec.decode(new byte[]{SlipFrameCodec.ESC}));
    }
}
