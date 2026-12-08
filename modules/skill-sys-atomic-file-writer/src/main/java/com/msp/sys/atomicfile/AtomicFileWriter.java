package com.msp.sys.atomicfile;

import java.io.BufferedOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.channels.Channels;
import java.nio.channels.FileChannel;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.Objects;

/**
 * Crash-safe atomic file writer.
 * <p>
 * Writes payload to a sibling temporary file in the same directory as the target,
 * flushes and fsyncs via {@link FileChannel#force(boolean)}, closes the handle, and
 * atomically replaces the target via {@link Files#move} with {@code ATOMIC_MOVE} and
 * {@code REPLACE_EXISTING} (falling back to {@code REPLACE_EXISTING} if the underlying
 * filesystem does not support atomic move).
 * If any step fails, the temporary file is cleaned up and the existing target file remains untouched.
 */
public final class AtomicFileWriter {

    private AtomicFileWriter() {
    }

    /**
     * Atomically writes bytes to {@code target} using {@link AtomicWriteOptions#defaults()}.
     */
    public static AtomicWriteResult writeBytes(Path target, byte[] content) throws IOException {
        return writeBytes(target, content, AtomicWriteOptions.defaults());
    }

    /**
     * Atomically writes bytes to {@code target} using custom {@link AtomicWriteOptions}.
     */
    public static AtomicWriteResult writeBytes(Path target, byte[] content, AtomicWriteOptions options)
            throws IOException {
        Objects.requireNonNull(target, "target must not be null");
        Objects.requireNonNull(content, "content must not be null");
        Objects.requireNonNull(options, "options must not be null");

        Path normalizedTarget = target.toAbsolutePath().normalize();
        Path parent = requireParentDirectory(normalizedTarget, options.createParentDirs());
        Path tempFile = Files.createTempFile(parent, options.tempPrefix(), options.tempSuffix());
        boolean moved = false;

        try {
            try (FileChannel channel = FileChannel.open(
                    tempFile,
                    StandardOpenOption.WRITE,
                    StandardOpenOption.TRUNCATE_EXISTING)) {
                ByteBuffer buffer = ByteBuffer.wrap(content);
                while (buffer.hasRemaining()) {
                    channel.write(buffer);
                }
                if (options.fsyncFile()) {
                    channel.force(true);
                }
            }

            boolean atomicUsed = moveIntoPlace(tempFile, normalizedTarget);
            moved = true;

            if (options.fsyncParentDir()) {
                bestEffortFsyncDirectory(parent);
            }

            return new AtomicWriteResult(normalizedTarget, content.length, atomicUsed);
        } finally {
            if (!moved) {
                cleanupQuietly(tempFile);
            }
        }
    }

    /**
     * Atomically writes UTF-8 text to {@code target} using {@link AtomicWriteOptions#defaults()}.
     */
    public static AtomicWriteResult writeString(Path target, String content) throws IOException {
        return writeString(target, content, StandardCharsets.UTF_8, AtomicWriteOptions.defaults());
    }

    /**
     * Atomically writes text encoded with {@code charset} to {@code target}.
     */
    public static AtomicWriteResult writeString(Path target, String content, Charset charset) throws IOException {
        return writeString(target, content, charset, AtomicWriteOptions.defaults());
    }

    /**
     * Atomically writes text encoded with {@code charset} and custom options to {@code target}.
     */
    public static AtomicWriteResult writeString(
            Path target,
            String content,
            Charset charset,
            AtomicWriteOptions options) throws IOException {
        Objects.requireNonNull(content, "content must not be null");
        Objects.requireNonNull(charset, "charset must not be null");
        return writeBytes(target, content.getBytes(charset), options);
    }

    /**
     * Atomically streams content to {@code target} via {@link CheckedOutputStreamConsumer}.
     * If the consumer throws an exception, the target file is left untouched and the temp file is deleted.
     */
    public static AtomicWriteResult writeStream(
            Path target,
            CheckedOutputStreamConsumer writer,
            AtomicWriteOptions options) throws IOException {
        Objects.requireNonNull(target, "target must not be null");
        Objects.requireNonNull(writer, "writer must not be null");
        Objects.requireNonNull(options, "options must not be null");

        Path normalizedTarget = target.toAbsolutePath().normalize();
        Path parent = requireParentDirectory(normalizedTarget, options.createParentDirs());
        Path tempFile = Files.createTempFile(parent, options.tempPrefix(), options.tempSuffix());
        boolean moved = false;

        try {
            long bytesWritten;
            try (FileChannel channel = FileChannel.open(
                    tempFile,
                    StandardOpenOption.WRITE,
                    StandardOpenOption.TRUNCATE_EXISTING)) {
                CountingOutputStream countingOut = new CountingOutputStream(
                        new BufferedOutputStream(Channels.newOutputStream(channel), 8192));
                writer.accept(countingOut);
                countingOut.flush();
                if (options.fsyncFile()) {
                    channel.force(true);
                }
                bytesWritten = countingOut.bytesWritten();
            }

            boolean atomicUsed = moveIntoPlace(tempFile, normalizedTarget);
            moved = true;

            if (options.fsyncParentDir()) {
                bestEffortFsyncDirectory(parent);
            }

            return new AtomicWriteResult(normalizedTarget, bytesWritten, atomicUsed);
        } finally {
            if (!moved) {
                cleanupQuietly(tempFile);
            }
        }
    }

    /**
     * Atomically streams content to {@code target} using {@link AtomicWriteOptions#defaults()}.
     */
    public static AtomicWriteResult writeStream(Path target, CheckedOutputStreamConsumer writer) throws IOException {
        return writeStream(target, writer, AtomicWriteOptions.defaults());
    }

    private static Path requireParentDirectory(Path normalizedTarget, boolean createParentDirs) throws IOException {
        Path parent = normalizedTarget.getParent();
        if (parent == null) {
            throw new IllegalArgumentException("Target path must have a parent directory: " + normalizedTarget);
        }
        if (createParentDirs) {
            Files.createDirectories(parent);
        } else if (!Files.isDirectory(parent)) {
            throw new IOException("Parent directory does not exist: " + parent);
        }
        return parent;
    }

    private static boolean moveIntoPlace(Path tempFile, Path target) throws IOException {
        try {
            Files.move(tempFile, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            return true;
        } catch (AtomicMoveNotSupportedException ex) {
            Files.move(tempFile, target, StandardCopyOption.REPLACE_EXISTING);
            return false;
        }
    }

    private static void bestEffortFsyncDirectory(Path directory) {
        try (FileChannel dirChannel = FileChannel.open(directory, StandardOpenOption.READ)) {
            dirChannel.force(true);
        } catch (IOException | UnsupportedOperationException ignored) {
            // Directory fsync is not supported on Windows NTFS or certain virtual filesystems.
        }
    }

    private static void cleanupQuietly(Path tempFile) {
        try {
            Files.deleteIfExists(tempFile);
        } catch (IOException ignored) {
            // Best-effort cleanup
        }
    }

    private static final class CountingOutputStream extends OutputStream {
        private final OutputStream delegate;
        private long count;

        private CountingOutputStream(OutputStream delegate) {
            this.delegate = delegate;
        }

        @Override
        public void write(int b) throws IOException {
            delegate.write(b);
            count++;
        }

        @Override
        public void write(byte[] b, int off, int len) throws IOException {
            delegate.write(b, off, len);
            count += len;
        }

        @Override
        public void flush() throws IOException {
            delegate.flush();
        }

        private long bytesWritten() {
            return count;
        }
    }
}
