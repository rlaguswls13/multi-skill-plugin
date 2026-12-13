package com.msp.sys.tailf;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

/**
 * Rotation-aware real-time {@code tail -f} log file follower.
 *
 * <p>Key characteristics:
 * <ul>
 *   <li>Detects both rename-and-recreate rotation (via {@link BasicFileAttributes#fileKey()} / inode change)
 *       and {@code copytruncate} rotation (via file size shrinking below the tracked byte offset).</li>
 *   <li>Buffers incomplete trailing lines across polls until {@code \n} arrives (stripping {@code \r} for CRLF).</li>
 *   <li>Opens and closes {@link FileChannel} inside {@code try-with-resources} on every poll so Windows
 *       never blocks external log rotation or {@code @TempDir} cleanup.</li>
 *   <li>Supports both manual polling ({@link #pollNewLines()} / {@link #pollEvents()}) and background
 *       scheduled following ({@link #startFollowing(Consumer)}).</li>
 * </ul>
 */
public final class TailFLogFollower implements AutoCloseable {

    private static final int READ_BUFFER_SIZE = 8192;

    private final TailFConfig config;
    private final ByteArrayOutputStream pendingLineBytes = new ByteArrayOutputStream();
    private final AtomicBoolean closed = new AtomicBoolean(false);

    private long offset;
    private Object lastFileKey;
    private boolean fileExisted;
    private long rotationCount;
    private ScheduledExecutorService executor;

    private TailFLogFollower(TailFConfig config) throws IOException {
        this.config = Objects.requireNonNull(config, "config must not be null");
        if (Files.exists(config.file())) {
            BasicFileAttributes attrs = Files.readAttributes(config.file(), BasicFileAttributes.class);
            this.fileExisted = true;
            this.lastFileKey = attrs.fileKey();
            this.offset = config.fromEnd() ? attrs.size() : 0L;
        } else {
            this.fileExisted = false;
            this.lastFileKey = null;
            this.offset = 0L;
        }
    }

    public static TailFLogFollower open(TailFConfig config) throws IOException {
        return new TailFLogFollower(config);
    }

    public static TailFLogFollower openFromStart(Path file) throws IOException {
        return new TailFLogFollower(TailFConfig.fromStart(file));
    }

    public static TailFLogFollower openFromEnd(Path file) throws IOException {
        return new TailFLogFollower(TailFConfig.fromEnd(file));
    }

    /**
     * Polls the target file for newly completed lines since the previous poll.
     */
    public synchronized List<String> pollNewLines() throws IOException {
        List<TailFEvent> events = pollEvents();
        List<String> lines = new ArrayList<>();
        for (TailFEvent event : events) {
            if (event.kind() == TailFEvent.Kind.LINE) {
                lines.add(event.line());
            }
        }
        return lines;
    }

    /**
     * Polls the target file for both lifecycle events (rotation, truncation, appearance/disappearance)
     * and newly completed lines.
     */
    public synchronized List<TailFEvent> pollEvents() throws IOException {
        ensureOpen();
        List<TailFEvent> events = new ArrayList<>();
        Path file = config.file();

        if (!Files.exists(file)) {
            if (fileExisted) {
                fileExisted = false;
                lastFileKey = null;
                offset = 0L;
                pendingLineBytes.reset();
                events.add(TailFEvent.lifecycle(TailFEvent.Kind.FILE_MISSING, 0L));
            }
            return events;
        }

        BasicFileAttributes attrs = Files.readAttributes(file, BasicFileAttributes.class);
        Object currentKey = attrs.fileKey();
        long currentSize = attrs.size();

        if (!fileExisted) {
            fileExisted = true;
            lastFileKey = currentKey;
            offset = 0L;
            pendingLineBytes.reset();
            events.add(TailFEvent.lifecycle(TailFEvent.Kind.FILE_APPEARED, 0L));
        } else if (isFileKeyChanged(lastFileKey, currentKey)) {
            lastFileKey = currentKey;
            offset = 0L;
            pendingLineBytes.reset();
            rotationCount++;
            events.add(TailFEvent.lifecycle(TailFEvent.Kind.ROTATED, 0L));
        } else if (currentSize < offset) {
            lastFileKey = currentKey;
            offset = 0L;
            pendingLineBytes.reset();
            rotationCount++;
            events.add(TailFEvent.lifecycle(TailFEvent.Kind.TRUNCATED, 0L));
        }

        if (currentSize > offset) {
            readAvailableBytes(file, events);
        }
        return events;
    }

    /**
     * Starts a background daemon polling thread that delivers newly completed lines to {@code onLine}.
     */
    public synchronized void startFollowing(Consumer<String> onLine) {
        Objects.requireNonNull(onLine, "onLine must not be null");
        startFollowingEvents(event -> {
            if (event.kind() == TailFEvent.Kind.LINE) {
                onLine.accept(event.line());
            }
        }, null);
    }

    /**
     * Starts a background daemon polling thread that delivers all {@link TailFEvent}s to {@code onEvent}.
     */
    public synchronized void startFollowingEvents(
            Consumer<TailFEvent> onEvent,
            Consumer<Throwable> onError
    ) {
        ensureOpen();
        Objects.requireNonNull(onEvent, "onEvent must not be null");
        if (executor != null) {
            throw new IllegalStateException("Background follower is already running");
        }
        long periodMs = Math.max(1L, config.pollInterval().toMillis());
        executor = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "tail-f-follower-" + config.file().getFileName());
            t.setDaemon(true);
            return t;
        });
        executor.scheduleWithFixedDelay(() -> {
            if (closed.get()) {
                return;
            }
            try {
                List<TailFEvent> events = pollEvents();
                for (TailFEvent event : events) {
                    if (closed.get()) {
                        return;
                    }
                    onEvent.accept(event);
                }
            } catch (Throwable t) {
                if (!closed.get() && onError != null) {
                    onError.accept(t);
                }
            }
        }, 0L, periodMs, TimeUnit.MILLISECONDS);
    }

    public synchronized long currentOffset() {
        return offset;
    }

    public synchronized long rotationCount() {
        return rotationCount;
    }

    public boolean isClosed() {
        return closed.get();
    }

    @Override
    public void close() {
        if (!closed.compareAndSet(false, true)) {
            return;
        }
        ScheduledExecutorService exec;
        synchronized (this) {
            exec = this.executor;
            this.executor = null;
        }
        if (exec != null) {
            exec.shutdownNow();
            try {
                exec.awaitTermination(2, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }

    private void readAvailableBytes(Path file, List<TailFEvent> events) throws IOException {
        ByteBuffer buffer = ByteBuffer.allocate(READ_BUFFER_SIZE);
        try (FileChannel channel = FileChannel.open(file, StandardOpenOption.READ)) {
            long channelSize = channel.size();
            if (channelSize < offset) {
                offset = 0L;
                pendingLineBytes.reset();
                rotationCount++;
                events.add(TailFEvent.lifecycle(TailFEvent.Kind.TRUNCATED, 0L));
            }
            channel.position(offset);
            while (true) {
                buffer.clear();
                int read = channel.read(buffer);
                if (read <= 0) {
                    break;
                }
                buffer.flip();
                byte[] array = buffer.array();
                for (int i = 0; i < read; i++) {
                    byte b = array[i];
                    offset++;
                    if (b == '\n') {
                        byte[] rawLine = pendingLineBytes.toByteArray();
                        pendingLineBytes.reset();
                        int len = rawLine.length;
                        if (len > 0 && rawLine[len - 1] == '\r') {
                            len--;
                        }
                        String decoded = new String(rawLine, 0, len, config.charset());
                        events.add(TailFEvent.line(decoded, offset));
                    } else {
                        pendingLineBytes.write(b);
                    }
                }
            }
        }
    }

    private static boolean isFileKeyChanged(Object previous, Object current) {
        return previous != null && current != null && !previous.equals(current);
    }

    private void ensureOpen() {
        if (closed.get()) {
            throw new IllegalStateException("TailFLogFollower is already closed");
        }
    }
}
