package com.msp.obs.mdcbridge;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class MdcContextBridgeTest {

    @AfterEach
    void tearDown() {
        MdcContextBridge.clear();
    }

    @Test
    void shouldRestorePreviousContextOnNestedScopeCloseAndBeIdempotent() {
        assertTrue(MdcContextBridge.current().isEmpty());

        try (MdcScope outer = MdcContextBridge.openScope("traceId", "trace-1")) {
            assertEquals("trace-1", MdcContextBridge.get("traceId"));

            MdcScope inner = MdcContextBridge.openScope(Map.of("spanId", "span-2", "traceId", "trace-override"));
            assertEquals("trace-override", MdcContextBridge.get("traceId"));
            assertEquals("span-2", MdcContextBridge.get("spanId"));

            inner.close();
            inner.close(); // idempotent second close must not corrupt outer state
            assertEquals("trace-1", MdcContextBridge.get("traceId"));
            assertNull(MdcContextBridge.get("spanId"));
        }

        assertTrue(MdcContextBridge.current().isEmpty());
    }

    @Test
    void shouldPropagateContextAcrossVirtualThreads() throws Exception {
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<String> capturedTrace = new AtomicReference<>();
        AtomicReference<Boolean> isVirtual = new AtomicReference<>(false);

        try (MdcScope ignored = MdcContextBridge.openScope(Map.of("traceId", "vt-trace-99", "tenant", "acme"))) {
            Thread vt = MdcContextBridge.startVirtualThread(() -> {
                isVirtual.set(Thread.currentThread().isVirtual());
                capturedTrace.set(MdcContextBridge.get("traceId") + ":" + MdcContextBridge.get("tenant"));
                latch.countDown();
            });
            assertTrue(latch.await(5, TimeUnit.SECONDS));
            vt.join(5_000L);
        }

        assertTrue(isVirtual.get());
        assertEquals("vt-trace-99:acme", capturedTrace.get());
        assertTrue(MdcContextBridge.current().isEmpty());
    }

    @Test
    void shouldPropagateContextAcrossWrappedExecutorServiceAndCleanWorkerThread() throws Exception {
        ExecutorService rawPool = Executors.newSingleThreadExecutor();
        ExecutorService wrapped = MdcContextBridge.wrap(rawPool);
        try {
            String workerObserved;
            try (MdcScope ignored = MdcContextBridge.openScope(Map.of("reqId", "req-42", "user", "alice"))) {
                Future<String> future = wrapped.submit(() ->
                        MdcContextBridge.get("reqId") + "/" + MdcContextBridge.get("user"));
                workerObserved = future.get(5, TimeUnit.SECONDS);
            }
            assertEquals("req-42/alice", workerObserved);

            // Verify raw worker thread has no leaked MDC after wrapped task completed
            Future<Boolean> rawWorkerEmpty = rawPool.submit(() -> MdcContextBridge.current().isEmpty());
            assertTrue(rawWorkerEmpty.get(5, TimeUnit.SECONDS));
        } finally {
            wrapped.shutdown();
            assertTrue(wrapped.awaitTermination(5, TimeUnit.SECONDS));
        }
    }

    @Test
    void shouldPropagateContextThroughCompletableFutureWrappedSupplierAndInvokeAll() throws Exception {
        ExecutorService pool = MdcContextBridge.wrap(Executors.newFixedThreadPool(2));
        try {
            try (MdcScope ignored = MdcContextBridge.openScope("correlationId", "corr-777")) {
                CompletableFuture<String> cf = CompletableFuture.supplyAsync(
                        MdcContextBridge.wrapSupplier(() -> MdcContextBridge.get("correlationId")), pool);
                assertEquals("corr-777", cf.get(5, TimeUnit.SECONDS));

                List<Future<String>> results = pool.invokeAll(List.of(
                        () -> MdcContextBridge.get("correlationId") + "-1",
                        () -> MdcContextBridge.get("correlationId") + "-2"
                ));
                assertEquals("corr-777-1", results.get(0).get(5, TimeUnit.SECONDS));
                assertEquals("corr-777-2", results.get(1).get(5, TimeUnit.SECONDS));
            }
        } finally {
            pool.shutdown();
            assertTrue(pool.awaitTermination(5, TimeUnit.SECONDS));
        }
    }

    @Test
    void shouldIsolateConcurrentVirtualThreadsWithDistinctContexts() throws Exception {
        ExecutorService vtExecutor = Executors.newVirtualThreadPerTaskExecutor();
        try {
            CountDownLatch startGate = new CountDownLatch(1);
            Future<String> f1;
            try (MdcScope ignored = MdcContextBridge.openScope("traceId", "A")) {
                f1 = vtExecutor.submit(MdcContextBridge.wrap(() -> {
                    startGate.await(5, TimeUnit.SECONDS);
                    return MdcContextBridge.get("traceId");
                }));
            }
            Future<String> f2;
            try (MdcScope ignored = MdcContextBridge.openScope("traceId", "B")) {
                f2 = vtExecutor.submit(MdcContextBridge.wrap(() -> {
                    startGate.await(5, TimeUnit.SECONDS);
                    return MdcContextBridge.get("traceId");
                }));
            }
            startGate.countDown();
            assertEquals("A", f1.get(5, TimeUnit.SECONDS));
            assertEquals("B", f2.get(5, TimeUnit.SECONDS));
        } finally {
            vtExecutor.shutdown();
            assertTrue(vtExecutor.awaitTermination(5, TimeUnit.SECONDS));
        }
    }

    @Test
    void shouldValidateMdcContextImmutabilityAndInvalidInputs() {
        MdcContext base = MdcContext.of("k1", "v1");
        MdcContext updated = base.with("k2", "v2");
        assertEquals(1, base.size());
        assertEquals(2, updated.size());
        assertEquals("v1", updated.get("k1"));
        assertEquals(MdcContext.empty(), base.without("k1"));

        assertThrows(UnsupportedOperationException.class, () -> updated.asMap().put("k3", "v3"));
        assertThrows(IllegalArgumentException.class, () -> MdcContext.of(" ", "v"));
        assertThrows(NullPointerException.class, () -> MdcContext.of("k", null));
        assertThrows(NullPointerException.class, () -> MdcContextBridge.wrap((Runnable) null));
    }
}
