package com.msp.sys.filelock;

import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Active advisory file lock handle that releases the OS lock and closes the underlying
 * {@link FileChannel} cleanly on {@link #close()}.
 */
public final class AdvisoryFileLock implements AutoCloseable {

    private final Path lockFile;
    private final FileChannel channel;
    private final FileLock fileLock;
    private final LockMetadata metadata;
    private final boolean deleteOnClose;
    private final AtomicBoolean closed = new AtomicBoolean(false);

    AdvisoryFileLock(
            Path lockFile,
            FileChannel channel,
            FileLock fileLock,
            LockMetadata metadata,
            boolean deleteOnClose
    ) {
        this.lockFile = Objects.requireNonNull(lockFile, "lockFile must not be null");
        this.channel = Objects.requireNonNull(channel, "channel must not be null");
        this.fileLock = Objects.requireNonNull(fileLock, "fileLock must not be null");
        this.metadata = Objects.requireNonNull(metadata, "metadata must not be null");
        this.deleteOnClose = deleteOnClose;
    }

    public Path lockFile() {
        return lockFile;
    }

    public LockMetadata metadata() {
        return metadata;
    }

    public boolean isValid() {
        return !closed.get() && fileLock.isValid() && channel.isOpen();
    }

    public boolean isClosed() {
        return closed.get();
    }

    @Override
    public void close() throws IOException {
        if (!closed.compareAndSet(false, true)) {
            return;
        }
        IOException firstError = null;
        try {
            if (fileLock.isValid()) {
                fileLock.release();
            }
        } catch (IOException e) {
            firstError = e;
        } finally {
            try {
                channel.close();
            } catch (IOException e) {
                if (firstError == null) {
                    firstError = e;
                } else {
                    firstError.addSuppressed(e);
                }
            }
        }
        if (deleteOnClose) {
            try {
                Files.deleteIfExists(lockFile);
            } catch (IOException e) {
                if (firstError == null) {
                    firstError = e;
                } else {
                    firstError.addSuppressed(e);
                }
            }
        }
        if (firstError != null) {
            throw firstError;
        }
    }
}
