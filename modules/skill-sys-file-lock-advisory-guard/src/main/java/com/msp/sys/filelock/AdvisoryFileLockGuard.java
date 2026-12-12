package com.msp.sys.filelock;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.channels.OverlappingFileLockException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

/**
 * Advisory file lock guard backed by {@link FileChannel#tryLock()} with safe channel cleanup,
 * same-JVM contention handling, timeout-bounded blocking acquisition, and stale lock diagnostics.
 */
public final class AdvisoryFileLockGuard {

    private static final Duration DEFAULT_POLL_INTERVAL = Duration.ofMillis(20);

    private AdvisoryFileLockGuard() {
    }

    /**
     * Attempts to acquire an exclusive advisory lock without blocking.
     *
     * @return an {@link AdvisoryFileLock} if acquired, or {@link Optional#empty()} if already locked
     */
    public static Optional<AdvisoryFileLock> tryLock(Path lockFile) throws IOException {
        return tryLock(lockFile, Thread.currentThread().getName(), false);
    }

    /**
     * Attempts to acquire an exclusive advisory lock without blocking, tagging the lock with an owner label.
     */
    public static Optional<AdvisoryFileLock> tryLock(Path lockFile, String owner) throws IOException {
        return tryLock(lockFile, owner, false);
    }

    /**
     * Attempts to acquire an exclusive advisory lock without blocking, with optional delete-on-close.
     */
    public static Optional<AdvisoryFileLock> tryLock(Path lockFile, String owner, boolean deleteOnClose)
            throws IOException {
        Objects.requireNonNull(lockFile, "lockFile must not be null");
        Path parent = lockFile.toAbsolutePath().normalize().getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }

        FileChannel channel = FileChannel.open(
                lockFile,
                StandardOpenOption.CREATE,
                StandardOpenOption.READ,
                StandardOpenOption.WRITE
        );
        try {
            FileLock lock;
            try {
                lock = channel.tryLock();
            } catch (OverlappingFileLockException e) {
                closeQuietly(channel);
                return Optional.empty();
            }
            if (lock == null) {
                closeQuietly(channel);
                return Optional.empty();
            }
            LockMetadata metadata = new LockMetadata(
                    ProcessHandle.current().pid(),
                    Instant.now(),
                    owner == null ? "" : owner
            );
            writeMetadata(channel, metadata);
            return Optional.of(new AdvisoryFileLock(lockFile, channel, lock, metadata, deleteOnClose));
        } catch (IOException | RuntimeException e) {
            closeQuietly(channel);
            throw e;
        }
    }

    /**
     * Attempts to acquire an exclusive advisory lock without blocking, throwing {@link FileLockConflictException}
     * if the lock is already held.
     */
    public static AdvisoryFileLock tryLockOrThrow(Path lockFile) throws IOException {
        return tryLockOrThrow(lockFile, Thread.currentThread().getName());
    }

    /**
     * Attempts to acquire an exclusive advisory lock without blocking, throwing {@link FileLockConflictException}
     * if the lock is already held.
     */
    public static AdvisoryFileLock tryLockOrThrow(Path lockFile, String owner) throws IOException {
        return tryLock(lockFile, owner, false).orElseThrow(() ->
                new FileLockConflictException(lockFile, "Advisory lock is already held: " + lockFile));
    }

    /**
     * Acquires an exclusive advisory lock, waiting up to {@code timeout} before throwing
     * {@link FileLockConflictException}.
     */
    public static AdvisoryFileLock lockBlocking(Path lockFile, Duration timeout) throws IOException {
        return lockBlocking(lockFile, Thread.currentThread().getName(), timeout, DEFAULT_POLL_INTERVAL);
    }

    /**
     * Acquires an exclusive advisory lock with explicit owner, timeout, and poll interval.
     */
    public static AdvisoryFileLock lockBlocking(
            Path lockFile,
            String owner,
            Duration timeout,
            Duration pollInterval
    ) throws IOException {
        Objects.requireNonNull(lockFile, "lockFile must not be null");
        Objects.requireNonNull(timeout, "timeout must not be null");
        Objects.requireNonNull(pollInterval, "pollInterval must not be null");
        if (timeout.isNegative()) {
            throw new IllegalArgumentException("timeout must not be negative");
        }
        if (pollInterval.isNegative() || pollInterval.isZero()) {
            throw new IllegalArgumentException("pollInterval must be positive");
        }

        long deadlineNanos = System.nanoTime() + timeout.toNanos();
        while (true) {
            Optional<AdvisoryFileLock> acquired = tryLock(lockFile, owner, false);
            if (acquired.isPresent()) {
                return acquired.get();
            }
            long remainingNanos = deadlineNanos - System.nanoTime();
            if (remainingNanos <= 0L) {
                throw new FileLockConflictException(
                        lockFile,
                        "Timed out after " + timeout.toMillis() + "ms waiting for advisory lock: " + lockFile
                );
            }
            long sleepMillis = Math.min(pollInterval.toMillis(), Math.max(1L, remainingNanos / 1_000_000L));
            try {
                Thread.sleep(sleepMillis);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new FileLockConflictException(
                        lockFile,
                        "Interrupted while waiting for advisory lock: " + lockFile,
                        e
                );
            }
        }
    }

    /**
     * Probes whether the lock file is currently actively locked.
     */
    public static boolean isLocked(Path lockFile) throws IOException {
        Objects.requireNonNull(lockFile, "lockFile must not be null");
        if (!Files.exists(lockFile)) {
            return false;
        }
        try (FileChannel channel = FileChannel.open(lockFile, StandardOpenOption.READ, StandardOpenOption.WRITE)) {
            try {
                FileLock probe = channel.tryLock();
                if (probe == null) {
                    return true;
                }
                probe.release();
                return false;
            } catch (OverlappingFileLockException e) {
                return true;
            }
        }
    }

    /**
     * Reads lock metadata from an unlocked lock file if present and parseable.
     */
    public static Optional<LockMetadata> readMetadata(Path lockFile) throws IOException {
        Objects.requireNonNull(lockFile, "lockFile must not be null");
        if (!Files.exists(lockFile)) {
            return Optional.empty();
        }
        String content = Files.readString(lockFile, StandardCharsets.UTF_8);
        return Optional.ofNullable(LockMetadata.parse(content));
    }

    /**
     * Detects whether a lock file is stale: it exists on disk, is NOT actively locked by any process,
     * and its recorded acquisition timestamp (or file last-modified time) is older than {@code maxAge}.
     */
    public static boolean isStale(Path lockFile, Duration maxAge) throws IOException {
        Objects.requireNonNull(lockFile, "lockFile must not be null");
        Objects.requireNonNull(maxAge, "maxAge must not be null");
        if (maxAge.isNegative()) {
            throw new IllegalArgumentException("maxAge must not be negative");
        }
        if (!Files.exists(lockFile) || isLocked(lockFile)) {
            return false;
        }
        Instant timestamp = readMetadata(lockFile)
                .map(LockMetadata::acquiredAt)
                .orElse(Files.getLastModifiedTime(lockFile).toInstant());
        Duration age = Duration.between(timestamp, Instant.now());
        return age.compareTo(maxAge) >= 0;
    }

    /**
     * Removes a stale lock file if {@link #isStale(Path, Duration)} is {@code true}.
     *
     * @return {@code true} if a stale lock file was deleted
     */
    public static boolean cleanStaleLock(Path lockFile, Duration maxAge) throws IOException {
        if (!isStale(lockFile, maxAge)) {
            return false;
        }
        return Files.deleteIfExists(lockFile);
    }

    private static void writeMetadata(FileChannel channel, LockMetadata metadata) throws IOException {
        byte[] bytes = metadata.serialize().getBytes(StandardCharsets.UTF_8);
        channel.truncate(0);
        channel.position(0);
        ByteBuffer buf = ByteBuffer.wrap(bytes);
        while (buf.hasRemaining()) {
            channel.write(buf);
        }
        channel.force(false);
    }

    private static void closeQuietly(FileChannel channel) {
        try {
            channel.close();
        } catch (IOException ignored) {
            // best-effort cleanup
        }
    }
}
