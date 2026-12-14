package com.msp.conc.speculative;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;

class SpeculativeBackupRequesterTest {

    @Test
    void usesPrimaryWithoutLaunchingBackupWhenFast() throws Exception {
        AtomicBoolean backupCalled = new AtomicBoolean(false);
        var res = SpeculativeBackupRequester.execute(
                () -> "primary-ok",
                () -> { backupCalled.set(true); return "backup-ok"; },
                Duration.ofMillis(200),
                Duration.ofSeconds(2)
        );
        assertEquals("primary-ok", res.value());
        assertFalse(res.fromBackup());
        assertFalse(res.backupLaunched());
        assertFalse(backupCalled.get());
    }

    @Test
    void launchesBackupWhenPrimaryExceedsHedgeDelay() throws Exception {
        var res = SpeculativeBackupRequester.execute(
                () -> { Thread.sleep(2000); return "primary-slow"; },
                () -> "backup-fast",
                Duration.ofMillis(20),
                Duration.ofSeconds(2)
        );
        assertEquals("backup-fast", res.value());
        assertTrue(res.fromBackup());
        assertTrue(res.backupLaunched());
    }

    @Test
    void fallsBackImmediatelyWhenPrimaryFailsEarly() throws Exception {
        var res = SpeculativeBackupRequester.execute(
                () -> { throw new IllegalStateException("primary error"); },
                () -> "backup-recovered",
                Duration.ofSeconds(5),
                Duration.ofSeconds(2)
        );
        assertEquals("backup-recovered", res.value());
        assertTrue(res.fromBackup());
    }

    @Test
    void throwsWhenBothPrimaryAndBackupFail() {
        assertThrows(IllegalStateException.class, () ->
                SpeculativeBackupRequester.execute(
                        () -> { throw new IllegalStateException("p-err"); },
                        () -> { throw new IllegalStateException("b-err"); },
                        Duration.ofMillis(50),
                        Duration.ofSeconds(2)
                ));
    }

    @Test
    void throwsTimeoutWhenBothExceedTotalTimeout() {
        assertThrows(TimeoutException.class, () ->
                SpeculativeBackupRequester.execute(
                        () -> { Thread.sleep(500); return "p"; },
                        () -> { Thread.sleep(500); return "b"; },
                        Duration.ofMillis(10),
                        Duration.ofMillis(40)
                ));
    }
}
