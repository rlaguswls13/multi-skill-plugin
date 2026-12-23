package com.msp.bin.wavriff;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class WavRiffHeaderCodecTest {

    @Test
    void roundTripsPcmHeaderAndComputesDuration() {
        byte[] header = WavRiffHeaderCodec.encodePcmHeader(2, 44_100, 16, 44_100 * 4 * 2); // 2 seconds stereo 16-bit
        assertEquals(44, header.length);
        var parsed = WavRiffHeaderCodec.parse(header);
        assertEquals(1, parsed.audioFormat());
        assertEquals(2, parsed.channels());
        assertEquals(44_100, parsed.sampleRate());
        assertEquals(16, parsed.bitsPerSample());
        assertEquals(2.0, parsed.durationSeconds(), 1e-9);
    }

    @Test
    void rejectsNonWaveHeader() {
        assertThrows(IllegalArgumentException.class, () -> WavRiffHeaderCodec.parse(new byte[44]));
    }

    @Test
    void rejectsInvalidEncodeParams() {
        assertThrows(IllegalArgumentException.class, () -> WavRiffHeaderCodec.encodePcmHeader(0, 44100, 16, 0));
    }
}
