package com.msp.cloud.prestop;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class GracefulPreStopCoordinatorTest {

    @Test
    void drainsInFlightRequestsCleanlyAndFailsReadinessImmediately() throws Exception {
        var coord = new GracefulPreStopCoordinator();
        assertTrue(coord.isReady());
        var scope = coord.tryEnterRequest();
        assertNotNull(scope);
        assertEquals(1, coord.inFlightCount());

        Thread releaser = new Thread(() -> {
            try { Thread.sleep(30); } catch (InterruptedException ignored) {}
            scope.close();
        });
        releaser.start();

        assertTrue(coord.beginPreStopAndDrain(1000));
        assertFalse(coord.isReady());
        assertEquals(GracefulPreStopCoordinator.Phase.STOPPED, coord.phase());
        assertNull(coord.tryEnterRequest());
        releaser.join();
    }

    @Test
    void returnsFalseWhenDrainTimesOutWithStuckRequest() throws Exception {
        var coord = new GracefulPreStopCoordinator();
        var stuck = coord.tryEnterRequest();
        assertNotNull(stuck);
        assertFalse(coord.beginPreStopAndDrain(30));
        assertEquals(GracefulPreStopCoordinator.Phase.STOPPED, coord.phase());
        stuck.close();
    }

    @Test
    void immediatelyDrainsWhenIdle() throws Exception {
        var coord = new GracefulPreStopCoordinator();
        assertTrue(coord.beginPreStopAndDrain(100));
        assertEquals(0, coord.inFlightCount());
    }
}
