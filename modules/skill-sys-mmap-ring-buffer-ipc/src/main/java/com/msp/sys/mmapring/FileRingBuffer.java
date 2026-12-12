package com.msp.sys.mmapring;

import java.io.EOFException;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Objects;
import java.util.Optional;

/**
 * Fixed-capacity file-backed ring buffer for local IPC using positional {@link FileChannel} I/O
 * and {@link ByteBuffer} framing.
 *
 * <p>Binary file layout (Big-Endian):
 * <pre>
 * Header (32 bytes):
 *   [0..3]   magic ("MRB1" = 0x4D524231)
 *   [4..7]   version (1)
 *   [8..11]  capacity (data region size in bytes)
 *   [12..15] writePos (0 .. capacity - 1)
 *   [16..19] readPos  (0 .. capacity - 1)
 *   [20..23] usedBytes (0 .. capacity)
 *   [24..31] totalFramesWritten (long)
 * Data region (capacity bytes at offset 32):
 *   Circular sequence of frames: [4-byte payloadLength][payload bytes]
 * </pre>
 *
 * <p>Avoids {@code MappedByteBuffer} so {@link #close()} deterministically releases OS file handles
 * on Windows and POSIX filesystems alike.
 */
public final class FileRingBuffer implements AutoCloseable {

    private static final int MAGIC = 0x4D524231; // "MRB1"
    private static final int VERSION = 1;
    private static final int HEADER_SIZE = 32;
    private static final int FRAME_LENGTH_PREFIX_BYTES = 4;
    private static final int MIN_CAPACITY = 8;

    private final Path file;
    private final FileChannel channel;
    private final int capacity;
    private boolean closed;

    private FileRingBuffer(Path file, FileChannel channel, int capacity) {
        this.file = file;
        this.channel = channel;
        this.capacity = capacity;
    }

    /**
     * Opens or initializes a file-backed ring buffer with the given fixed data capacity.
     */
    public static FileRingBuffer open(Path file, int capacity) throws IOException {
        Objects.requireNonNull(file, "file must not be null");
        if (capacity < MIN_CAPACITY) {
            throw new IllegalArgumentException("capacity must be at least " + MIN_CAPACITY + " bytes");
        }
        Path parent = file.toAbsolutePath().normalize().getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }

        FileChannel channel = FileChannel.open(
                file,
                StandardOpenOption.CREATE,
                StandardOpenOption.READ,
                StandardOpenOption.WRITE
        );
        try {
            long size = channel.size();
            if (size == 0L) {
                Header initial = new Header(capacity, 0, 0, 0, 0L);
                writeHeader(channel, initial);
                // Pre-allocate full fixed-capacity backing file
                writeFully(channel, ByteBuffer.wrap(new byte[]{0}), (long) HEADER_SIZE + capacity - 1L);
                return new FileRingBuffer(file, channel, capacity);
            }
            if (size < HEADER_SIZE) {
                throw new IOException("Corrupted ring buffer file (smaller than header): " + file);
            }
            Header existing = readHeader(channel);
            if (existing.capacity != capacity) {
                throw new IllegalArgumentException(
                        "Existing ring buffer capacity (" + existing.capacity
                                + ") does not match requested capacity (" + capacity + ")");
            }
            return new FileRingBuffer(file, channel, existing.capacity);
        } catch (IOException | RuntimeException e) {
            try {
                channel.close();
            } catch (IOException suppressed) {
                e.addSuppressed(suppressed);
            }
            throw e;
        }
    }

    /**
     * Opens an already-initialized ring buffer file without requiring the caller to specify capacity.
     */
    public static FileRingBuffer openExisting(Path file) throws IOException {
        Objects.requireNonNull(file, "file must not be null");
        if (!Files.exists(file)) {
            throw new IOException("Ring buffer file does not exist: " + file);
        }
        FileChannel channel = FileChannel.open(file, StandardOpenOption.READ, StandardOpenOption.WRITE);
        try {
            if (channel.size() < HEADER_SIZE) {
                throw new IOException("Corrupted ring buffer file (smaller than header): " + file);
            }
            Header existing = readHeader(channel);
            return new FileRingBuffer(file, channel, existing.capacity);
        } catch (IOException | RuntimeException e) {
            try {
                channel.close();
            } catch (IOException suppressed) {
                e.addSuppressed(suppressed);
            }
            throw e;
        }
    }

    /**
     * Writes a length-prefixed frame into the ring buffer.
     *
     * @param payload frame bytes (non-null; may be empty)
     * @return {@code true} if written, {@code false} if insufficient free space is available
     * @throws IllegalArgumentException if {@code 4 + payload.length > capacity}
     */
    public synchronized boolean write(byte[] payload) throws IOException {
        ensureOpen();
        Objects.requireNonNull(payload, "payload must not be null");
        int frameSize = FRAME_LENGTH_PREFIX_BYTES + payload.length;
        if (frameSize > capacity) {
            throw new IllegalArgumentException(
                    "Frame size (" + frameSize + " bytes) exceeds ring buffer capacity (" + capacity + " bytes)");
        }

        Header header = readHeader(channel);
        int free = capacity - header.usedBytes;
        if (frameSize > free) {
            return false;
        }

        byte[] lenPrefix = new byte[FRAME_LENGTH_PREFIX_BYTES];
        ByteBuffer.wrap(lenPrefix).putInt(payload.length);

        writeWrapped(header.writePos, lenPrefix);
        if (payload.length > 0) {
            int payloadOffset = (header.writePos + FRAME_LENGTH_PREFIX_BYTES) % capacity;
            writeWrapped(payloadOffset, payload);
        }

        int newWritePos = (header.writePos + frameSize) % capacity;
        int newUsed = header.usedBytes + frameSize;
        Header updated = new Header(capacity, newWritePos, header.readPos, newUsed, header.totalFramesWritten + 1L);
        writeHeader(channel, updated);
        return true;
    }

    /**
     * Convenience method to write a UTF-8 string frame.
     */
    public synchronized boolean writeUtf8(String message) throws IOException {
        Objects.requireNonNull(message, "message must not be null");
        return write(message.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * Reads and consumes the next length-prefixed frame from the ring buffer.
     *
     * @return the next frame payload, or {@link Optional#empty()} if the buffer is empty
     */
    public synchronized Optional<byte[]> read() throws IOException {
        ensureOpen();
        Header header = readHeader(channel);
        if (header.usedBytes == 0) {
            return Optional.empty();
        }
        if (header.usedBytes < FRAME_LENGTH_PREFIX_BYTES) {
            throw new IOException("Corrupted ring buffer: usedBytes (" + header.usedBytes + ") < 4");
        }

        byte[] lenPrefix = readWrapped(header.readPos, FRAME_LENGTH_PREFIX_BYTES);
        int payloadLen = ByteBuffer.wrap(lenPrefix).getInt();
        int frameSize = FRAME_LENGTH_PREFIX_BYTES + payloadLen;
        if (payloadLen < 0 || frameSize > header.usedBytes) {
            throw new IOException("Corrupted ring buffer frame length: " + payloadLen
                    + " (usedBytes=" + header.usedBytes + ")");
        }

        byte[] payload = payloadLen == 0
                ? new byte[0]
                : readWrapped((header.readPos + FRAME_LENGTH_PREFIX_BYTES) % capacity, payloadLen);

        int newReadPos = (header.readPos + frameSize) % capacity;
        int newUsed = header.usedBytes - frameSize;
        Header updated = new Header(capacity, header.writePos, newReadPos, newUsed, header.totalFramesWritten);
        writeHeader(channel, updated);
        return Optional.of(payload);
    }

    /**
     * Convenience method to read the next frame as a UTF-8 string.
     */
    public synchronized Optional<String> readUtf8() throws IOException {
        return read().map(bytes -> new String(bytes, StandardCharsets.UTF_8));
    }

    /**
     * Returns the number of unread bytes (including 4-byte frame length prefixes) currently stored.
     */
    public synchronized int available() throws IOException {
        ensureOpen();
        return readHeader(channel).usedBytes;
    }

    /**
     * Returns the number of free bytes currently available for new frames.
     */
    public synchronized int freeSpace() throws IOException {
        ensureOpen();
        return capacity - readHeader(channel).usedBytes;
    }

    public int capacity() {
        return capacity;
    }

    public Path file() {
        return file;
    }

    public synchronized long totalFramesWritten() throws IOException {
        ensureOpen();
        return readHeader(channel).totalFramesWritten;
    }

    public synchronized boolean isEmpty() throws IOException {
        return available() == 0;
    }

    /**
     * Resets read/write pointers to empty state without resizing the backing file.
     */
    public synchronized void reset() throws IOException {
        ensureOpen();
        Header header = readHeader(channel);
        writeHeader(channel, new Header(capacity, 0, 0, 0, header.totalFramesWritten));
    }

    /**
     * Forces pending writes to the underlying storage device.
     */
    public synchronized void force() throws IOException {
        ensureOpen();
        channel.force(false);
    }

    @Override
    public synchronized void close() throws IOException {
        if (!closed) {
            closed = true;
            channel.close();
        }
    }

    private void ensureOpen() {
        if (closed) {
            throw new IllegalStateException("FileRingBuffer is already closed: " + file);
        }
    }

    private void writeWrapped(int dataOffset, byte[] bytes) throws IOException {
        int firstPart = Math.min(bytes.length, capacity - dataOffset);
        writeFully(channel, ByteBuffer.wrap(bytes, 0, firstPart), (long) HEADER_SIZE + dataOffset);
        if (firstPart < bytes.length) {
            writeFully(channel, ByteBuffer.wrap(bytes, firstPart, bytes.length - firstPart), HEADER_SIZE);
        }
    }

    private byte[] readWrapped(int dataOffset, int length) throws IOException {
        byte[] result = new byte[length];
        int firstPart = Math.min(length, capacity - dataOffset);
        readFully(channel, ByteBuffer.wrap(result, 0, firstPart), (long) HEADER_SIZE + dataOffset);
        if (firstPart < length) {
            readFully(channel, ByteBuffer.wrap(result, firstPart, length - firstPart), HEADER_SIZE);
        }
        return result;
    }

    private static Header readHeader(FileChannel channel) throws IOException {
        ByteBuffer buf = ByteBuffer.allocate(HEADER_SIZE);
        readFully(channel, buf, 0L);
        buf.flip();
        int magic = buf.getInt();
        if (magic != MAGIC) {
            throw new IOException("Invalid ring buffer magic: 0x" + Integer.toHexString(magic));
        }
        int version = buf.getInt();
        if (version != VERSION) {
            throw new IOException("Unsupported ring buffer version: " + version);
        }
        int cap = buf.getInt();
        int writePos = buf.getInt();
        int readPos = buf.getInt();
        int usedBytes = buf.getInt();
        long totalFrames = buf.getLong();
        if (cap < MIN_CAPACITY || writePos < 0 || writePos >= cap || readPos < 0 || readPos >= cap
                || usedBytes < 0 || usedBytes > cap) {
            throw new IOException("Corrupted ring buffer header metadata");
        }
        return new Header(cap, writePos, readPos, usedBytes, totalFrames);
    }

    private static void writeHeader(FileChannel channel, Header header) throws IOException {
        ByteBuffer buf = ByteBuffer.allocate(HEADER_SIZE);
        buf.putInt(MAGIC);
        buf.putInt(VERSION);
        buf.putInt(header.capacity);
        buf.putInt(header.writePos);
        buf.putInt(header.readPos);
        buf.putInt(header.usedBytes);
        buf.putLong(header.totalFramesWritten);
        buf.flip();
        writeFully(channel, buf, 0L);
    }

    private static void writeFully(FileChannel channel, ByteBuffer buf, long position) throws IOException {
        long pos = position;
        while (buf.hasRemaining()) {
            int written = channel.write(buf, pos);
            if (written < 0) {
                throw new IOException("Failed to write to FileChannel at position " + pos);
            }
            pos += written;
        }
    }

    private static void readFully(FileChannel channel, ByteBuffer buf, long position) throws IOException {
        long pos = position;
        while (buf.hasRemaining()) {
            int read = channel.read(buf, pos);
            if (read < 0) {
                throw new EOFException("Unexpected EOF reading FileChannel at position " + pos);
            }
            pos += read;
        }
    }

    private record Header(int capacity, int writePos, int readPos, int usedBytes, long totalFramesWritten) {
    }
}
