package com.msp.cloud.maintgate;

import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.*;

class MaintenanceModeGateTest {

    @Test
    void blocksRegularTrafficWith503AndAllowsBypassIpAndToken() {
        var gate = new MaintenanceModeGate()
                .allowBypassIp("10.0.0.1")
                .allowBypassToken("ops-secret");
        gate.enable("Scheduled DB upgrade", Duration.ofMinutes(15));

        var blocked = gate.evaluate("203.0.113.5", null);
        assertFalse(blocked.allowed());
        assertEquals(503, blocked.httpStatus());
        assertEquals(900L, blocked.retryAfterSeconds());

        assertTrue(gate.evaluate("10.0.0.1", null).allowed());
        assertTrue(gate.evaluate("203.0.113.5", "ops-secret").allowed());
    }

    @Test
    void allowsAllTrafficWhenDisabled() {
        var gate = new MaintenanceModeGate();
        assertFalse(gate.isMaintenanceActive());
        assertTrue(gate.evaluate("1.2.3.4", null).allowed());
        gate.enable("Down", Duration.ofSeconds(60));
        gate.disable();
        assertTrue(gate.evaluate("1.2.3.4", null).allowed());
    }

    @Test
    void rejectsNullBypassValues() {
        var gate = new MaintenanceModeGate();
        assertThrows(NullPointerException.class, () -> gate.allowBypassIp(null));
        assertThrows(NullPointerException.class, () -> gate.allowBypassToken(null));
    }
}
