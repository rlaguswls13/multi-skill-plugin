package com.msp.cloud.circuitcfg;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CircuitConfigReloaderTest {

    @Test
    void reloadsAtomicallyNotifiesListenersAndSupportsRollback() {
        var init = new CircuitConfigReloader.CircuitConfig(1, 0.5, 10, Duration.ofSeconds(30), 3);
        var reloader = new CircuitConfigReloader(init);
        List<Long> versions = new ArrayList<>();
        reloader.addListener(c -> versions.add(c.version()));

        var v2 = reloader.reload(0.25, 20, Duration.ofSeconds(15), 5);
        assertEquals(2L, v2.version());
        assertEquals(0.25, reloader.current().failureRateThreshold(), 1e-9);

        var rolled = reloader.rollback();
        assertEquals(1L, rolled.version());
        assertEquals(List.of(2L, 1L), versions);
    }

    @Test
    void keepsPreviousConfigIntactOnInvalidReload() {
        var init = new CircuitConfigReloader.CircuitConfig(1, 0.5, 10, Duration.ofSeconds(30), 3);
        var reloader = new CircuitConfigReloader(init);
        assertThrows(IllegalArgumentException.class, () -> reloader.reload(1.5, 10, Duration.ofSeconds(5), 1));
        assertEquals(1L, reloader.current().version());
    }

    @Test
    void rejectsRollbackWithNoHistory() {
        var reloader = new CircuitConfigReloader(
                new CircuitConfigReloader.CircuitConfig(1, 0.5, 10, Duration.ofSeconds(10), 1));
        assertThrows(IllegalStateException.class, reloader::rollback);
    }
}
