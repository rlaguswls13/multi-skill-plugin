package com.msp.sys.wal;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.zip.CRC32;

/**
 * Crash-safe Append-Only Write-Ahead Log (WAL) with per-record CRC32 checksums,
 * sequential replay, and automatic partial/corrupted tail truncation recovery.
 *
 * <p>Binary record layout (Big-Endian):
 * <pre>
 * +---------------+------------------+---------------+---------------+--------------------+
 * | MAGIC (4 B)   | SEQUENCE (8 B)   | LENGTH (4 B)  | CRC32 (4 B)   | PAYLOAD (LENGTH B) |
 * | 0x57414C31    | 1-based long     | payload len   | CRC(seq+len+p)| raw bytes          |
 * +---------------+------------------+---------------+---------------+--------------------+
 * </pre>
 */
public final class WriteAheadLog implements AutoCloseable {

    static final int MAGIC = 0x57414C31; // "WAL1"
    static final int HEADER_SIZE = 20;   // 4 (magic) + 8 (seq) + 4 (len) + 4 (crc32)
    static final int MAX_RECORD_PAYLOAD_BYTES = 64 * 1024 * 1024; // 64 MiB safety cap

    private final Path path;
    private final boolean fsyncOnAppend;
    private final FileChannel channel;
    private final WalRecoveryReport recoveryReport;

    private long lastSequence;
    private long writePosition;
    private boolean closed;

    private WriteAheadLog(
            Path path,
            boolean fsyncOnAppend,
            FileChannel channel,
            WalRecoveryReport recoveryReport) {
        this.path = path;
        this.fsyncOnAppend = fsyncOnAppend;
        this.channel = channel;
        this.recoveryReport = recoveryReport;
        this.lastSequence = recoveryReport.lastSequence();
        this.writePosition = recoveryReport.validEndOffset();
    }

    /**
     * Opens (or creates) a WAL file with {@code fsyncOnAppend = true} and performs automatic
     * recovery truncation if a partial or corrupted tail is present.
     */
    public static WriteAheadLog open(Path logFile) throws IOException {
        return open(logFile, true);
    }

    /**
     * Opens (or creates) a WAL file with configurable fsync behavior and performs automatic
     * recovery truncation if a partial or corrupted tail is present.
     */
    public static WriteAheadLog open(Path logFile, boolean fsyncOnAppend) throws IOException {
        Objects.requireNonNull(logFile, "logFile must not be null");
        Path normalized = logFile.toAbsolutePath().normalize();
        Path parent = normalized.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }

        FileChannel ch = FileChannel.open(
                normalized,
                StandardOpenOption.CREATE,
                StandardOpenOption.READ,
                StandardOpenOption.WRITE);

        try {
            WalRecoveryReport report = scanAndRecover(ch);
            return new WriteAheadLog(normalized, fsyncOnAppend, ch, report);
        } catch (Throwable t) {
            try {
                ch.close();
            } catch (IOException suppressed) {
                t.addSuppressed(suppressed);
            }
            throw t;
        }
    }

    /**
     * Returns the recovery report generated when this WAL was opened.
     */
    public WalRecoveryReport recoveryReport() {
        return recoveryReport;
    }

    /**
     * Appends a binary payload to the log and returns its assigned 1-based sequence number.
     */
    public synchronized long append(byte[] payload) throws IOException {
        ensureOpen();
        Objects.requireNonNull(payload, "payload must not be null");
        if (payload.length > MAX_RECORD_PAYLOAD_BYTES) {
            throw new IllegalArgumentException(
                    "Payload exceeds max record size (" + MAX_RECORD_PAYLOAD_BYTES + " bytes)");
        }

        long nextSeq = lastSequence + 1;
        int crc = computeCrc32(nextSeq, payload);

        ByteBuffer buffer = ByteBuffer.allocate(HEADER_SIZE + payload.length);
        buffer.putInt(MAGIC);
        buffer.putLong(nextSeq);
        buffer.putInt(payload.length);
        buffer.putInt(crc);
        buffer.put(payload);
        buffer.flip();

        long pos = writePosition;
        while (buffer.hasRemaining()) {
            int written = channel.write(buffer, pos);
            pos += written;
        }

        if (fsyncOnAppend) {
            channel.force(false);
        }

        lastSequence = nextSeq;
        writePosition = pos;
        return nextSeq;
    }

    /**
     * Appends a UTF-8 string payload to the log and returns its assigned 1-based sequence number.
     */
    public long appendUtf8(String payload) throws IOException {
        Objects.requireNonNull(payload, "payload must not be null");
        return append(payload.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * Reads all valid records sequentially from offset 0.
     */
    public synchronized List<WalRecord> readAll() throws IOException {
        ensureOpen();
        List<WalRecord> records = new ArrayList<>();
        replay(records::add);
        return List.copyOf(records);
    }

    /**
     * Replays all valid records sequentially from offset 0 into the given consumer.
     *
     * @return number of records replayed
     */
    public synchronized int replay(Consumer<WalRecord> consumer) throws IOException {
        ensureOpen();
        Objects.requireNonNull(consumer, "consumer must not be null");

        long offset = 0;
        int count = 0;
        ByteBuffer headerBuf = ByteBuffer.allocate(HEADER_SIZE);

        while (offset + HEADER_SIZE <= writePosition) {
            headerBuf.clear();
            if (!readFully(channel, headerBuf, offset)) {
                break;
            }
            headerBuf.flip();

            int magic = headerBuf.getInt();
            long seq = headerBuf.getLong();
            int len = headerBuf.getInt();
            int storedCrc = headerBuf.getInt();

            if (magic != MAGIC || seq < 1 || len < 0 || len > MAX_RECORD_PAYLOAD_BYTES) {
                throw new IOException("Unexpected WAL header corruption at offset " + offset);
            }
            if (offset + HEADER_SIZE + len > writePosition) {
                throw new IOException("Unexpected truncated record at offset " + offset);
            }

            byte[] payload = new byte[len];
            if (len > 0) {
                ByteBuffer payloadBuf = ByteBuffer.wrap(payload);
                if (!readFully(channel, payloadBuf, offset + HEADER_SIZE)) {
                    throw new IOException("Failed to read payload at offset " + offset);
                }
            }

            int actualCrc = computeCrc32(seq, payload);
            if (actualCrc != storedCrc) {
                throw new IOException("CRC32 mismatch during replay at sequence " + seq);
            }

            consumer.accept(new WalRecord(seq, offset, payload));
            offset += HEADER_SIZE + len;
            count++;
        }

        return count;
    }

    /**
     * Forces all buffered data and metadata to the underlying storage device.
     */
    public synchronized void sync() throws IOException {
        ensureOpen();
        channel.force(true);
    }

    public synchronized long lastSequence() {
        return lastSequence;
    }

    public synchronized long sizeBytes() {
        return writePosition;
    }

    public Path path() {
        return path;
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
            throw new IllegalStateException("WriteAheadLog is already closed");
        }
    }

    private static WalRecoveryReport scanAndRecover(FileChannel ch) throws IOException {
        long fileSize = ch.size();
        long offset = 0;
        int validCount = 0;
        long lastSeq = 0;
        boolean corrupted = false;

        ByteBuffer headerBuf = ByteBuffer.allocate(HEADER_SIZE);

        while (offset < fileSize) {
            if (offset + HEADER_SIZE > fileSize) {
                corrupted = true;
                break;
            }

            headerBuf.clear();
            if (!readFully(ch, headerBuf, offset)) {
                corrupted = true;
                break;
            }
            headerBuf.flip();

            int magic = headerBuf.getInt();
            long seq = headerBuf.getLong();
            int len = headerBuf.getInt();
            int storedCrc = headerBuf.getInt();

            if (magic != MAGIC || seq != lastSeq + 1 || len < 0 || len > MAX_RECORD_PAYLOAD_BYTES) {
                corrupted = true;
                break;
            }
            if (offset + HEADER_SIZE + len > fileSize) {
                corrupted = true;
                break;
            }

            byte[] payload = new byte[len];
            if (len > 0) {
                ByteBuffer payloadBuf = ByteBuffer.wrap(payload);
                if (!readFully(ch, payloadBuf, offset + HEADER_SIZE)) {
                    corrupted = true;
                    break;
                }
            }

            int actualCrc = computeCrc32(seq, payload);
            if (actualCrc != storedCrc) {
                corrupted = true;
                break;
            }

            validCount++;
            lastSeq = seq;
            offset += HEADER_SIZE + len;
        }

        long truncatedBytes = 0;
        if (corrupted && offset < fileSize) {
            truncatedBytes = fileSize - offset;
            ch.truncate(offset);
            ch.force(true);
        }

        return new WalRecoveryReport(validCount, lastSeq, offset, truncatedBytes, corrupted);
    }

    private static boolean readFully(FileChannel ch, ByteBuffer dst, long position) throws IOException {
        long pos = position;
        while (dst.hasRemaining()) {
            int read = ch.read(dst, pos);
            if (read < 0) {
                return false;
            }
            pos += read;
        }
        return true;
    }

    private static int computeCrc32(long sequence, byte[] payload) {
        CRC32 crc32 = new CRC32();
        ByteBuffer meta = ByteBuffer.allocate(12);
        meta.putLong(sequence);
        meta.putInt(payload.length);
        crc32.update(meta.array());
        if (payload.length > 0) {
            crc32.update(payload);
        }
        return (int) crc32.getValue();
    }
}
