package com.msp.conc.scope;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;

class StructuredScopeCoordinatorTest {

    @Test
    void invokeAllFailFastPreservesTaskOrder() throws Exception {
        List<String> res = StructuredScopeCoordinator.invokeAllFailFast(List.of(
                () -> { Thread.sleep(20); return "A"; },
                () -> "B",
                () -> "C"
        ), Duration.ofSeconds(2));
        assertEquals(List.of("A", "B", "C"), res);
    }

    @Test
    void invokeAllFailFastCancelsSiblingsOnError() {
        AtomicBoolean siblingInterrupted = new AtomicBoolean(false);
        CountDownLatch siblingStarted = new CountDownLatch(1);

        assertThrows(IllegalStateException.class, () ->
                StructuredScopeCoordinator.invokeAllFailFast(List.of(
                        () -> {
                            siblingStarted.countDown();
                            try {
                                Thread.sleep(5000);
                            } catch (InterruptedException ie) {
                                siblingInterrupted.set(true);
                            }
                            return "slow";
                        },
                        () -> {
                            siblingStarted.await();
                            throw new IllegalStateException("boom");
                        }
                ), Duration.ofSeconds(2)));
        assertTrue(siblingInterrupted.get());
    }

    @Test
    void invokeAnyFirstSuccessReturnsFastestHealthyResult() throws Exception {
        String winner = StructuredScopeCoordinator.invokeAnyFirstSuccess(List.of(
                () -> { throw new RuntimeException("primary failed"); },
                () -> "fast-replica",
                () -> { Thread.sleep(2000); return "slow-replica"; }
        ), Duration.ofSeconds(2));
        assertEquals("fast-replica", winner);
    }

    @Test
    void throwsTimeoutExceptionWhenDeadlineExceeded() {
        assertThrows(TimeoutException.class, () ->
                StructuredScopeCoordinator.invokeAllFailFast(List.of(
                        () -> { Thread.sleep(500); return 1; }
                ), Duration.ofMillis(30)));
    }

    @Test
    void handlesEmptyTaskLists() throws Exception {
        assertEquals(List.of(), StructuredScopeCoordinator.invokeAllFailFast(List.<Callable<String>>of(), Duration.ofSeconds(1)));
        assertThrows(IllegalArgumentException.class, () ->
                StructuredScopeCoordinator.invokeAnyFirstSuccess(List.<Callable<String>>of(), Duration.ofSeconds(1)));
    }
}
