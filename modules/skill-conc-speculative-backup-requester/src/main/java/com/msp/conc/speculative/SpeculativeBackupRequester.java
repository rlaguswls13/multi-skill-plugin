package com.msp.conc.speculative;

import java.time.Duration;
import java.util.Objects;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletionService;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorCompletionService;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Speculative backup requester: launches primary request and triggers backup if primary exceeds hedgeDelay (Pure Java 21).
 */
public final class SpeculativeBackupRequester {

    public record SpeculativeResult<T>(T value, boolean fromBackup, boolean backupLaunched) {
    }

    private SpeculativeBackupRequester() {
    }

    public static <T> SpeculativeResult<T> execute(Callable<T> primary, Callable<T> backup,
                                                   Duration hedgeDelay, Duration totalTimeout) throws Exception {
        Objects.requireNonNull(primary, "primary");
        Objects.requireNonNull(backup, "backup");
        Objects.requireNonNull(hedgeDelay, "hedgeDelay");
        Objects.requireNonNull(totalTimeout, "totalTimeout");

        long deadlineNanos = System.nanoTime() + totalTimeout.toNanos();
        try (ExecutorService exec = Executors.newVirtualThreadPerTaskExecutor()) {
            record Tagged<V>(V value, boolean backup) {}
            CompletionService<Tagged<T>> cs = new ExecutorCompletionService<>(exec);
            Future<Tagged<T>> f1 = cs.submit(() -> new Tagged<>(primary.call(), false));
            Future<Tagged<T>> f2 = null;
            boolean backupLaunched = false;

            try {
                long waitForPrimary = Math.min(hedgeDelay.toNanos(), Math.max(0L, deadlineNanos - System.nanoTime()));
                Future<Tagged<T>> first = cs.poll(waitForPrimary, TimeUnit.NANOSECONDS);
                Throwable primaryError = null;
                if (first != null) {
                    try {
                        Tagged<T> res = first.get();
                        return new SpeculativeResult<>(res.value(), false, false);
                    } catch (ExecutionException ee) {
                        primaryError = ee.getCause();
                    }
                }

                // Primary either timed out past hedgeDelay or failed -> launch backup
                backupLaunched = true;
                f2 = cs.submit(() -> new Tagged<>(backup.call(), true));
                int remaining = (first == null) ? 2 : 1;
                Throwable lastError = primaryError;

                for (int i = 0; i < remaining; i++) {
                    long remNanos = deadlineNanos - System.nanoTime();
                    if (remNanos <= 0) {
                        throw new TimeoutException("Speculative request timed out");
                    }
                    Future<Tagged<T>> done = cs.poll(remNanos, TimeUnit.NANOSECONDS);
                    if (done == null) {
                        throw new TimeoutException("Speculative request timed out");
                    }
                    try {
                        Tagged<T> res = done.get();
                        return new SpeculativeResult<>(res.value(), res.backup(), backupLaunched);
                    } catch (ExecutionException ee) {
                        lastError = ee.getCause();
                    }
                }
                if (lastError instanceof Exception e) throw e;
                throw new IllegalStateException("Both primary and backup failed", lastError);
            } finally {
                f1.cancel(true);
                if (f2 != null) f2.cancel(true);
            }
        }
    }
}
