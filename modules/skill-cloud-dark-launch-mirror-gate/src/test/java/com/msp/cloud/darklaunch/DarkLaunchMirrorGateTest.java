package com.msp.cloud.darklaunch;

import org.junit.jupiter.api.Test;

import java.util.Objects;

import static org.junit.jupiter.api.Assertions.*;

class DarkLaunchMirrorGateTest {

    @Test
    void isolatesShadowErrorsAndReturnsPrimaryResponse() {
        var gate = new DarkLaunchMirrorGate<String, String>(
                100,
                req -> "primary:" + req,
                req -> { throw new IllegalStateException("shadow crash"); },
                Objects::equals
        );
        assertEquals("primary:hello", gate.execute("req-1", "hello"));
        assertEquals(1L, gate.stats().mirroredCount());
        assertEquals(1L, gate.stats().shadowErrors());
    }

    @Test
    void detectsShadowResponseMismatches() {
        var gate = new DarkLaunchMirrorGate<String, Integer>(
                100,
                String::length,
                s -> s.length() + 1,
                Objects::equals
        );
        assertEquals(4, gate.execute("k1", "test"));
        assertEquals(1L, gate.stats().responseMismatches());
    }

    @Test
    void respectsZeroAndOutOfRangePercent() {
        var zero = new DarkLaunchMirrorGate<String, String>(0, s -> s, s -> s, Objects::equals);
        zero.execute("k", "v");
        assertEquals(0L, zero.stats().mirroredCount());
        assertThrows(IllegalArgumentException.class,
                () -> new DarkLaunchMirrorGate<String, String>(101, s -> s, s -> s, Objects::equals));
    }
}
