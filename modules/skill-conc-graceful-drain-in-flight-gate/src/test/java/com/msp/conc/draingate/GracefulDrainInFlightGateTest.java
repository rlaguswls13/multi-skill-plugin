package com.msp.conc.draingate;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GracefulDrainInFlightGateTest {

    @Test
    void rejectsNewArrivalsOnceDrainingAndAwaitsInFlightCompletion() throws Exception {
        var gate = new GracefulDrainInFlightGate();
        var permit = gate.tryEnter().orElseThrow();
        assertEquals(1, gate.inFlightCount());

        var drainStarted = new CountDownLatch(1);
        var drainFuture = CompletableFuture.supplyAsync(() -> {
            drainStarted.countDown();
            try {
                return gate.beginDrainAndAwait(Duration.ofSeconds(3));
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return false;
            }
        });
        assertTrue(drainStarted.await(2, TimeUnit.SECONDS));
        permit.close();
        assertTrue(drainFuture.get(3, TimeUnit.SECONDS));
        assertTrue(gate.isDraining());
        assertTrue(gate.tryEnter().isEmpty());
    }

    @Test
    void returnsFalseWhenDrainTimesOutWithStuckWork() throws Exception {
        var gate = new GracefulDrainInFlightGate();
        try (var ignored = gate.tryEnter().orElseThrow()) {
            assertFalse(gate.beginDrainAndAwait(Duration.ofMillis(20)));
        }
        assertEquals(0, gate.inFlightCount());
    }

    @Test
    void drainsImmediatelyWhenIdle() throws Exception {
        var gate = new GracefulDrainInFlightGate();
        assertTrue(gate.beginDrainAndAwait(Duration.ofMillis(50)));
        assertTrue(gate.tryEnter().isEmpty());
    }
}
