package com.msp.bin.reedsolomon;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

class ReedSolomonGf256CodecTest {

    @Test
    void encodesAndRecoversTwoLostDataShards() {
        var rs = new ReedSolomonGf256Codec(4, 2);
        byte[][] data = {
                "ABCD1234".getBytes(StandardCharsets.UTF_8),
                "EFGH5678".getBytes(StandardCharsets.UTF_8),
                "IJKL9012".getBytes(StandardCharsets.UTF_8),
                "MNOP3456".getBytes(StandardCharsets.UTF_8)
        };
        byte[][] encoded = rs.encode(data);
        assertEquals(6, encoded.length);

        // Lose shards 0 and 2
        encoded[0] = new byte[8];
        encoded[2] = new byte[8];
        boolean[] present = {false, true, false, true, true, true};

        byte[][] recovered = rs.reconstructData(encoded, present);
        for (int i = 0; i < 4; i++) {
            assertArrayEquals(data[i], recovered[i]);
        }
    }

    @Test
    void throwsWhenTooManyShardsMissing() {
        var rs = new ReedSolomonGf256Codec(3, 1);
        byte[][] encoded = rs.encode(new byte[][]{{1, 2}, {3, 4}, {5, 6}});
        assertThrows(IllegalArgumentException.class,
                () -> rs.reconstructData(encoded, new boolean[]{false, false, true, true}));
    }

    @Test
    void validatesShardConfiguration() {
        assertThrows(IllegalArgumentException.class, () -> new ReedSolomonGf256Codec(0, 2));
        assertThrows(IllegalArgumentException.class, () -> new ReedSolomonGf256Codec(200, 60));
    }
}
