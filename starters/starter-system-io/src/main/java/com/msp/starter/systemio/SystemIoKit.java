package com.msp.starter.systemio;

import com.msp.sys.atomicfile.AtomicFileWriter;
import com.msp.sys.atomicfile.AtomicWriteOptions;
import com.msp.sys.atomicfile.AtomicWriteResult;
import com.msp.sys.atomicfile.CheckedOutputStreamConsumer;
import com.msp.sys.cliargs.CliParseResult;
import com.msp.sys.cliargs.PosixCliParser;
import com.msp.sys.dotenv.DotenvDocument;
import com.msp.sys.dotenv.DotenvParser;
import com.msp.sys.pathjail.PathJailGuard;
import com.msp.sys.wal.WriteAheadLog;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Map;

/**
 * Unified Facade Kit for the {@code starter-system-io} domain bundle (Group G10).
 *
 * <p>Aggregates 5 zero-dependency Java 21 System &amp; File I/O skills:
 * <ol>
 *   <li>{@link AtomicFileWriter} — Crash-safe atomic file writer with sibling temp file &amp; fsync</li>
 *   <li>{@link WriteAheadLog} — Append-only WAL with CRC32 checksums and tail truncation recovery</li>
 *   <li>{@link PathJailGuard} — Chroot-style path traversal &amp; symlink escape guard</li>
 *   <li>{@link DotenvParser} — {@code .env} file parser with quotes, multiline, {@code export}, and interpolation</li>
 *   <li>{@link PosixCliParser} — POSIX/GNU CLI argument parser with bundled flags, {@code --}, and subcommands</li>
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
}
