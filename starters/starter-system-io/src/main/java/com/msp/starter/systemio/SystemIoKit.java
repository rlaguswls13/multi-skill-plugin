package com.msp.starter.systemio;

import com.msp.sys.atomicfile.AtomicFileWriter;
import com.msp.sys.atomicfile.AtomicWriteOptions;
import com.msp.sys.atomicfile.AtomicWriteResult;
import com.msp.sys.atomicfile.CheckedOutputStreamConsumer;
import com.msp.sys.casblob.ContentAddressedBlobStore;
import com.msp.sys.cliargs.CliParseResult;
import com.msp.sys.cliargs.PosixCliParser;
import com.msp.sys.dotenv.DotenvDocument;
import com.msp.sys.dotenv.DotenvParser;
import com.msp.sys.filelock.AdvisoryFileLock;
import com.msp.sys.filelock.AdvisoryFileLockGuard;
import com.msp.sys.mmapring.FileRingBuffer;
import com.msp.sys.pathjail.PathJailGuard;
import com.msp.sys.rollingfile.RollingFileAppender;
import com.msp.sys.rollingfile.RollingFileConfig;
import com.msp.sys.sstable.SstableMetadata;
import com.msp.sys.sstable.SstableReader;
import com.msp.sys.sstable.SstableWriter;
import com.msp.sys.wal.WriteAheadLog;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import java.util.SortedMap;

/**
 * Unified Facade Kit for the {@code starter-system-io} domain bundle (Group G10).
 *
 * <p>Aggregates 10 zero-dependency Java 21 System &amp; File I/O skills:
 * <ol>
 *   <li>{@link AtomicFileWriter} — Crash-safe atomic file writer with sibling temp file &amp; fsync</li>
 *   <li>{@link WriteAheadLog} — Append-only WAL with CRC32 checksums and tail truncation recovery</li>
 *   <li>{@link PathJailGuard} — Chroot-style path traversal &amp; symlink escape guard</li>
 *   <li>{@link DotenvParser} — {@code .env} file parser with quotes, multiline, {@code export}, and interpolation</li>
 *   <li>{@link PosixCliParser} — POSIX/GNU CLI argument parser with bundled flags, {@code --}, and subcommands</li>
 *   <li>{@link AdvisoryFileLockGuard} — Non-blocking &amp; timeout advisory file lock guard with stale detection</li>
 *   <li>{@link FileRingBuffer} — Fixed-capacity file-backed ring buffer for local IPC with wrap-around framing</li>
 *   <li>{@link SstableWriter} / {@link SstableReader} — Lightweight sorted SSTable writer &amp; sparse-index reader</li>
 *   <li>{@link ContentAddressedBlobStore} — SHA-256 content-addressed local blob store ({@code aa/bb/<hash>})</li>
 *   <li>{@link RollingFileAppender} — Size-based rolling file appender with optional GZIP compression</li>
 * </ol>
 */
public final class SystemIoKit {

    private SystemIoKit() {
    }

    // -------------------------------------------------------------------------
    // 1. Atomic File Writer
    // -------------------------------------------------------------------------

    public static AtomicWriteResult writeAtomically(Path target, byte[] content) throws IOException {
        return AtomicFileWriter.writeBytes(target, content);
    }

    public static AtomicWriteResult writeAtomically(Path target, byte[] content, AtomicWriteOptions options)
            throws IOException {
        return AtomicFileWriter.writeBytes(target, content, options);
    }

    public static AtomicWriteResult writeAtomically(Path target, String content) throws IOException {
        return AtomicFileWriter.writeString(target, content);
    }

    public static AtomicWriteResult writeStreamAtomically(Path target, CheckedOutputStreamConsumer writer)
            throws IOException {
        return AtomicFileWriter.writeStream(target, writer);
    }

    // -------------------------------------------------------------------------
    // 2. Append-Only Write-Ahead Log (WAL)
    // -------------------------------------------------------------------------

    public static WriteAheadLog openWal(Path logFile) throws IOException {
        return WriteAheadLog.open(logFile);
    }

    public static WriteAheadLog openWal(Path logFile, boolean fsyncOnAppend) throws IOException {
        return WriteAheadLog.open(logFile, fsyncOnAppend);
    }

    // -------------------------------------------------------------------------
    // 3. Path Traversal Jail Guard
    // -------------------------------------------------------------------------

    public static PathJailGuard createPathJail(Path rootDirectory) throws IOException {
        return PathJailGuard.of(rootDirectory);
    }

    public static Path resolveSafePath(Path rootDirectory, String relativePath) throws IOException {
        return PathJailGuard.of(rootDirectory).resolve(relativePath);
    }

    // -------------------------------------------------------------------------
    // 4. .env File Parser & Loader
    // -------------------------------------------------------------------------

    public static DotenvDocument parseDotenv(String content) {
        return DotenvParser.parse(content);
    }

    public static DotenvDocument parseDotenv(String content, Map<String, String> baseEnvironment) {
        return DotenvParser.parse(content, baseEnvironment);
    }

    public static DotenvDocument loadDotenvFile(Path envFile) throws IOException {
        return DotenvParser.parseFile(envFile);
    }

    public static DotenvDocument loadDotenvFile(Path envFile, Map<String, String> baseEnvironment) throws IOException {
        return DotenvParser.parseFile(envFile, baseEnvironment);
    }

    // -------------------------------------------------------------------------
    // 5. POSIX/GNU CLI Argument Parser
    // -------------------------------------------------------------------------

    public static CliParseResult parseCliArgs(String... args) {
        return PosixCliParser.parse(args);
    }

    public static PosixCliParser.Builder cliParserBuilder() {
        return PosixCliParser.builder();
    }

    // -------------------------------------------------------------------------
    // 6. Advisory File Lock Guard
    // -------------------------------------------------------------------------

    public static Optional<AdvisoryFileLock> tryFileLock(Path lockFile) throws IOException {
        return AdvisoryFileLockGuard.tryLock(lockFile);
    }

    public static Optional<AdvisoryFileLock> tryFileLock(Path lockFile, String owner) throws IOException {
        return AdvisoryFileLockGuard.tryLock(lockFile, owner);
    }

    public static AdvisoryFileLock acquireFileLock(Path lockFile, Duration timeout) throws IOException {
        return AdvisoryFileLockGuard.lockBlocking(lockFile, timeout);
    }

    public static boolean cleanStaleFileLock(Path lockFile, Duration maxAge) throws IOException {
        return AdvisoryFileLockGuard.cleanStaleLock(lockFile, maxAge);
    }

    // -------------------------------------------------------------------------
    // 7. File-Backed Ring Buffer IPC
    // -------------------------------------------------------------------------

    public static FileRingBuffer openRingBuffer(Path file, int capacityBytes) throws IOException {
        return FileRingBuffer.open(file, capacityBytes);
    }

    public static FileRingBuffer openExistingRingBuffer(Path file) throws IOException {
        return FileRingBuffer.openExisting(file);
    }

    // -------------------------------------------------------------------------
    // 8. LSM Memtable & SSTable Lite
    // -------------------------------------------------------------------------

    public static SstableMetadata flushSstable(SortedMap<String, byte[]> memtable, Path outputFile)
            throws IOException {
        return SstableWriter.flush(memtable, outputFile);
    }

    public static SstableMetadata flushSstable(
            SortedMap<String, byte[]> memtable,
            Path outputFile,
            int sparseIndexInterval
    ) throws IOException {
        return SstableWriter.flush(memtable, outputFile, sparseIndexInterval);
    }

    public static SstableReader openSstable(Path sstableFile) throws IOException {
        return SstableReader.open(sstableFile);
    }

    // -------------------------------------------------------------------------
    // 9. Content-Addressed Blob Store (SHA-256)
    // -------------------------------------------------------------------------

    public static ContentAddressedBlobStore openBlobStore(Path rootDirectory) throws IOException {
        return ContentAddressedBlobStore.open(rootDirectory);
    }

    // -------------------------------------------------------------------------
    // 10. Size-Based Rolling File Appender
    // -------------------------------------------------------------------------

    public static RollingFileAppender openRollingLog(Path activeFile, long maxFileSizeBytes, int maxBackups)
            throws IOException {
        return RollingFileAppender.open(activeFile, maxFileSizeBytes, maxBackups);
    }

    public static RollingFileAppender openRollingLog(RollingFileConfig config) throws IOException {
        return RollingFileAppender.open(config);
    }
}
