package com.msp.conc.asyncdedup;

import org.junit.jupiter.api.Test;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

class IdempotentAsyncTaskDedupTest {

    @Test
    void mergesConcurrentInFlightCallsForSameKey() {
        var dedup = new IdempotentAsyncTaskDedup<String, String>();
        var gate = new CompletableFuture<String>();
        var calls = new AtomicInteger();

        var f1 = dedup.execute("k1", () -> { calls.incrementAndGet(); return gate; });
        var f2 = dedup.execute("k1", () -> { calls.incrementAndGet(); return CompletableFuture.completedFuture("other"); });

        assertSame(f1, f2);
        assertEquals(1, calls.get());
        assertEquals(1, dedup.inFlightCount());

        gate.complete("shared-result");
        assertEquals("shared-result", f1.join());
        assertEquals("shared-result", f2.join());
        assertEquals(0, dedup.inFlightCount());
    }

    @Test
    void allowsNewExecutionAfterPreviousCompletes() {
        var dedup = new IdempotentAsyncTaskDedup<String, Integer>();
        var calls = new AtomicInteger();
        assertEquals(1, dedup.execute("k", () -> CompletableFuture.completedFuture(calls.incrementAndGet())).join());
        assertEquals(2, dedup.execute("k", () -> CompletableFuture.completedFuture(calls.incrementAndGet())).join());
    }

    @Test
    void cleansUpInFlightOnFailure() {
        var dedup = new IdempotentAsyncTaskDedup<String, String>();
        var failed = dedup.execute("bad", () -> CompletableFuture.failedFuture(new IllegalStateException("boom")));
        assertThrows(CompletionException.class, failed::join);
        assertEquals(0, dedup.inFlightCount());
    }
}
