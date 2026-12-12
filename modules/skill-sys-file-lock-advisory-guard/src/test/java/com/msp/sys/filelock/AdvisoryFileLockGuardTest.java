package com.msp.sys.filelock;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AdvisoryFileLockGuardTest {

    @Test
    void tryLockAcquiresWritesMetadataAndReleasesOnClose(@TempDir Path tempDir) throws IOException {
        Path lockFile = tempDir.resolve("locks/worker.lock");

        try (AdvisoryFileLock lock = AdvisoryFileLockGuard.tryLock(lockFile, "worker-1").orElseThrow()) {
            assertTrue(lock.isValid());
            assertFalse(lock.isClosed());
            assertEquals("worker-1", lock.metadata().owner());
            assertEquals(ProcessHandle.current().pid(), lock.metadata().pid());
            assertTrue(AdvisoryFileLockGuard.isLocked(lockFile));
        }

        assertFalse(AdvisoryFileLockGuard.isLocked(lockFile));
        Optional<LockMetadata> metadata = AdvisoryFileLockGuard.readMetadata(lockFile);
        assertTrue(metadata.isPresent());
        assertEquals("worker-1", metadata.get().owner());
    }

    @Test
    void nonBlockingConflictReturnsEmptyAndThrowsOnTryLockOrThrow(@TempDir Path tempDir) throws IOException {
        Path lockFile = tempDir.resolve("sync.lock");

        try (AdvisoryFileLock first = AdvisoryFileLockGuard.tryLockOrThrow(lockFile, "holder-A")) {
            assertTrue(first.isValid());
            assertTrue(AdvisoryFileLockGuard.tryLock(lockFile, "holder-B").isEmpty());
            FileLockConflictException ex = assertThrows(
                    FileLockConflictException.class,
                    () -> AdvisoryFileLockGuard.tryLockOrThrow(lockFile, "holder-B")
            );
            assertEquals(lockFile, ex.lockFile());
        }
    }

    @Test
    void deleteOnCloseRemovesLockFileCleanly(@TempDir Path tempDir) throws IOException {
        Path lockFile = tempDir.resolve("ephemeral.lock");

        try (AdvisoryFileLock lock = AdvisoryFileLockGuard.tryLock(lockFile, "ephemeral", true).orElseThrow()) {
            assertTrue(Files.exists(lockFile));
            assertTrue(lock.isValid());
        }

        assertFalse(Files.exists(lockFile));
    }

    @Test
    void lockBlockingWaitsUntilContendingThreadReleases(@TempDir Path tempDir) throws Exception {
        Path lockFile = tempDir.resolve("blocking.lock");
        CountDownLatch acquiredFirst = new CountDownLatch(1);
        ExecutorService pool = Executors.newSingleThreadExecutor();
        try {
            Future<?> holder = pool.submit(() -> {
                try (AdvisoryFileLock lock = AdvisoryFileLockGuard.tryLockOrThrow(lockFile, "first")) {
                    acquiredFirst.countDown();
                    Thread.sleep(120);
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
            });

            assertTrue(acquiredFirst.await(2, TimeUnit.SECONDS));
            try (AdvisoryFileLock second = AdvisoryFileLockGuard.lockBlocking(lockFile, Duration.ofSeconds(3))) {
                assertTrue(second.isValid());
            }
            holder.get(3, TimeUnit.SECONDS);
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void lockBlockingTimesOutWhenLockRemainsHeld(@TempDir Path tempDir) throws IOException {
        Path lockFile = tempDir.resolve("timeout.lock");

        try (AdvisoryFileLock ignored = AdvisoryFileLockGuard.tryLockOrThrow(lockFile, "long-holder")) {
            assertThrows(
                    FileLockConflictException.class,
                    () -> AdvisoryFileLockGuard.lockBlocking(lockFile, Duration.ofMillis(80))
            );
        }
    }

    @Test
    void staleLockDetectionAndCleanupWorksSafely(@TempDir Path tempDir) throws IOException {
        Path lockFile = tempDir.resolve("stale.lock");
        LockMetadata oldMeta = new LockMetadata(99999L, Instant.now().minusSeconds(600), "crashed-worker");
        Files.writeString(lockFile, oldMeta.serialize(), StandardCharsets.UTF_8);

        assertFalse(AdvisoryFileLockGuard.isLocked(lockFile));
        assertTrue(AdvisoryFileLockGuard.isStale(lockFile, Duration.ofSeconds(60)));
        assertTrue(AdvisoryFileLockGuard.cleanStaleLock(lockFile, Duration.ofSeconds(60)));
        assertFalse(Files.exists(lockFile));
    }

    @Test
    void invalidArgumentsThrowExceptions(@TempDir Path tempDir) {
        Path lockFile = tempDir.resolve("arg.lock");
        assertThrows(NullPointerException.class, () -> AdvisoryFileLockGuard.tryLock(null));
        assertThrows(IllegalArgumentException.class,
                () -> AdvisoryFileLockGuard.lockBlocking(lockFile, Duration.ofMillis(-1)));
        assertThrows(IllegalArgumentException.class,
                () -> AdvisoryFileLockGuard.isStale(lockFile, Duration.ofSeconds(-5)));
    }
}
