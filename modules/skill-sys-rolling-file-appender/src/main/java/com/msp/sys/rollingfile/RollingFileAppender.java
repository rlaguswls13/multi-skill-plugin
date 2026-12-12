package com.msp.sys.rollingfile;

import java.io.BufferedOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.Objects;
import java.util.zip.GZIPOutputStream;

/**
 * Thread-safe, size-based rolling file appender that rotates {@code app.log} &rarr; {@code app.log.1}
 * &rarr; {@code app.log.2} up to {@code maxBackups}, with optional GZIP compression of rotated archives
 * and clean {@link AutoCloseable} resource management.
 */
public final class RollingFileAppender implements AutoCloseable {

    private final RollingFileConfig config;
    private OutputStream outputStream;
    private long currentFileSize;
    private long rotationCount;
    private boolean closed;

    private RollingFileAppender(RollingFileConfig config, OutputStream outputStream, long currentFileSize) {
        this.config = config;
        this.outputStream = outputStream;
        this.currentFileSize = currentFileSize;
    }

    /**
     * Opens a rolling file appender with the given configuration, creating parent directories if needed.
     */
    public static RollingFileAppender open(RollingFileConfig config) throws IOException {
        Objects.requireNonNull(config, "config must not be null");
        Path active = config.activeFile().toAbsolutePath().normalize();
        Path parent = active.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        long existingSize = Files.exists(active) ? Files.size(active) : 0L;
        OutputStream out = openAppendStream(active);
        return new RollingFileAppender(config, out, existingSize);
    }

    /**
     * Convenience factory for an uncompressed rolling file appender.
     */
    public static RollingFileAppender open(Path activeFile, long maxFileSizeBytes, int maxBackups) throws IOException {
        return open(RollingFileConfig.of(activeFile, maxFileSizeBytes, maxBackups));
    }

    /**
     * Appends raw bytes, rotating the active file first if adding {@code data} would exceed
     * {@link RollingFileConfig#maxFileSizeBytes()} (when the active file is non-empty).
     */
    public synchronized void append(byte[] data) throws IOException {
        ensureOpen();
        Objects.requireNonNull(data, "data must not be null");
        if (data.length == 0) {
            return;
        }
        if (currentFileSize > 0L && currentFileSize + data.length > config.maxFileSizeBytes()) {
            rotate();
        }
        outputStream.write(data);
        currentFileSize += data.length;
        if (config.flushOnWrite()) {
            outputStream.flush();
        }
    }

    /**
     * Appends a UTF-8 line terminated with {@code '\n'}.
     */
    public synchronized void appendLine(String line) throws IOException {
        Objects.requireNonNull(line, "line must not be null");
        append((line + "\n").getBytes(StandardCharsets.UTF_8));
    }

    /**
     * Forces an immediate rollover of the active file.
     */
    public synchronized void rotateNow() throws IOException {
        ensureOpen();
        rotate();
    }

    public synchronized void flush() throws IOException {
        ensureOpen();
        outputStream.flush();
    }

    public RollingFileConfig config() {
        return config;
    }

    public Path activeFile() {
        return config.activeFile();
    }

    public synchronized long currentFileSize() {
        return currentFileSize;
    }

    public synchronized long rotationCount() {
        return rotationCount;
    }

    /**
     * Returns the path for rotated backup {@code index} (1-based: {@code .1} or {@code .1.gz}).
     */
    public Path backupPath(int index) {
        if (index < 1) {
            throw new IllegalArgumentException("Backup index must be >= 1");
        }
        Path active = config.activeFile();
        String suffix = config.compressRotated() ? "." + index + ".gz" : "." + index;
        String fileName = active.getFileName().toString() + suffix;
        Path parent = active.getParent();
        return parent == null ? Path.of(fileName) : parent.resolve(fileName);
    }

    @Override
    public synchronized void close() throws IOException {
        if (closed) {
            return;
        }
        closed = true;
        if (outputStream != null) {
            try {
                outputStream.flush();
            } finally {
                OutputStream toClose = outputStream;
                outputStream = null;
                toClose.close();
            }
        }
    }

    private void rotate() throws IOException {
        // Close active stream FIRST so Windows permits renaming/deleting activeFile
        if (outputStream != null) {
            outputStream.flush();
            outputStream.close();
            outputStream = null;
        }

        Path active = config.activeFile();
        int maxBackups = config.maxBackups();
        if (maxBackups == 0) {
            Files.deleteIfExists(active);
        } else {
            Files.deleteIfExists(backupPath(maxBackups));
            for (int i = maxBackups - 1; i >= 1; i--) {
                Path src = backupPath(i);
                if (Files.exists(src)) {
                    Files.move(src, backupPath(i + 1), StandardCopyOption.REPLACE_EXISTING);
                }
            }
            if (Files.exists(active)) {
                Path firstBackup = backupPath(1);
                if (config.compressRotated()) {
                    compressToGzip(active, firstBackup);
                    Files.deleteIfExists(active);
                } else {
                    Files.move(active, firstBackup, StandardCopyOption.REPLACE_EXISTING);
                }
            }
        }

        outputStream = openAppendStream(active);
        currentFileSize = 0L;
        rotationCount++;
    }

    private static void compressToGzip(Path source, Path targetGz) throws IOException {
        try (InputStream in = Files.newInputStream(source);
             GZIPOutputStream gz = new GZIPOutputStream(new BufferedOutputStream(
                     Files.newOutputStream(
                             targetGz,
                             StandardOpenOption.CREATE,
                             StandardOpenOption.TRUNCATE_EXISTING,
                             StandardOpenOption.WRITE
                     )))) {
            in.transferTo(gz);
        }
    }

    private static OutputStream openAppendStream(Path file) throws IOException {
        return new BufferedOutputStream(Files.newOutputStream(
                file,
                StandardOpenOption.CREATE,
                StandardOpenOption.APPEND,
                StandardOpenOption.WRITE
        ));
    }

    private void ensureOpen() {
        if (closed) {
            throw new IllegalStateException("RollingFileAppender is already closed: " + config.activeFile());
        }
    }
}
