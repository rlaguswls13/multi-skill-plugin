# 💾 starter-system-io

> **System, OS Process, File I/O & Storage Starter Bundle (10 Skills) — Atomic File Writer, CRC32 WAL, Path Jail Guard, `.env` Parser, POSIX CLI Args Parser, Advisory File Lock, File Ring Buffer IPC, LSM SSTable Lite, SHA-256 CAS Blob Store, and Rolling File Appender**

Zero-dependency Java 21 domain starter aggregating 10 single-purpose system & file I/O modules behind the unified `SystemIoKit` facade.

## Included Modules

### Batch 1
- `skill-sys-atomic-file-writer` — Crash-safe atomic file writer (sibling temp file + `FileChannel.force(true)` + `ATOMIC_MOVE` with fallback)
- `skill-sys-wal-append-only-log` — Append-only Write-Ahead Log (WAL) with per-record CRC32 checksums, sequential replay, and corrupted tail truncation recovery
- `skill-sys-path-traversal-jail-guard` — Chroot-style path traversal guard blocking `../`, NUL bytes, absolute/drive paths, and symlink escapes
- `skill-sys-dotenv-file-parser-loader` — `.env` file parser supporting comments (`#`), single/double quotes, multiline values, `export KEY=VAL`, and `${VAR:-default}` interpolation
- `skill-sys-cli-args-posix-parser` — POSIX/GNU CLI argument parser supporting `--key=value`, `--flag`, `-abc` bundled flags, `--` positional separator, and subcommands

### Batch 2
- `skill-sys-file-lock-advisory-guard` — `FileChannel.tryLock()` & timeout-bounded advisory file lock guard with `AutoCloseable` safety and stale lock cleanup
- `skill-sys-mmap-ring-buffer-ipc` — Fixed-capacity file-backed `FileChannel`/`ByteBuffer` ring buffer for local IPC with 4-byte length-prefix wrap-around framing
- `skill-sys-lsm-memtable-sstable-lite` — Lightweight sorted SSTable writer & sparse-index binary-search reader with range scan and tombstone support
- `skill-sys-content-addressed-blob-store` — SHA-256 content-addressed local blob store with sharded `aa/bb/<hash>` layout, deduplication, and bit-rot verification
- `skill-sys-rolling-file-appender` — Size-based rolling file appender rotating `app.log` -> `app.log.1` -> `app.log.2` with optional GZIP compression and `AutoCloseable` safety

## Gradle Dependency
```groovy
dependencies {
    implementation 'com.msp:starter-system-io:2.0.0'
}
```

### JitPack
```groovy
repositories {
    maven { url 'https://jitpack.io' }
}

dependencies {
    implementation 'com.github.rlaguswls13.multi-skill-plugin:starter-system-io:2.0.0'
}
```

## Quick Start (`SystemIoKit`)
```java
import com.msp.starter.systemio.SystemIoKit;
import com.msp.sys.cliargs.CliParseResult;
import com.msp.sys.dotenv.DotenvDocument;
import com.msp.sys.pathjail.PathJailGuard;
import com.msp.sys.wal.WriteAheadLog;

import java.nio.file.Path;

// 1. Parse POSIX/GNU CLI arguments
CliParseResult cli = SystemIoKit.cliParserBuilder()
        .subcommands("serve", "migrate")
        .option("env-file", 'e', ".env", "Path to .env file")
        .flag("verbose", 'v', "Verbose logging")
        .build()
        .parseArgs("serve", "-v", "--env-file=config/app.env");

// 2. Confine file paths inside a chroot-style jail root
PathJailGuard jail = SystemIoKit.createPathJail(Path.of("/var/app/workspace"));
Path safeEnvPath = jail.resolve(cli.optionOrDefault("env-file", ".env"));
Path safeWalPath = jail.resolve("data/events.wal");

// 3. Atomically write configuration (crash-safe temp file + fsync + atomic replace)
SystemIoKit.writeAtomically(safeEnvPath, """
        export APP_PORT=8080
        JDBC_URL="jdbc:postgresql://localhost:5432/${DB_NAME:-appdb}"
        """);

// 4. Parse & load .env file with variable interpolation
DotenvDocument env = SystemIoKit.loadDotenvFile(safeEnvPath);
int port = env.getInt("APP_PORT", 3000);
String jdbcUrl = env.get("JDBC_URL");

// 5. Append durable CRC32-protected records to Write-Ahead Log & replay
try (WriteAheadLog wal = SystemIoKit.openWal(safeWalPath)) {
    long seq = wal.appendUtf8("SERVER_START port=" + port);
    wal.replay(rec -> System.out.println(rec.sequence() + ": " + rec.payloadAsUtf8()));
}
```

### Batch 2 Quick Start (Locking, Ring Buffer IPC, SSTable, CAS Blob Store & Rolling Logs)
```java
import com.msp.starter.systemio.SystemIoKit;
import com.msp.sys.casblob.ContentAddressedBlobStore;
import com.msp.sys.filelock.AdvisoryFileLock;
import com.msp.sys.mmapring.FileRingBuffer;
import com.msp.sys.rollingfile.RollingFileAppender;
import com.msp.sys.rollingfile.RollingFileConfig;
import com.msp.sys.sstable.SstableReader;
import com.msp.sys.sstable.SstableWriter;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.SortedMap;
import java.util.TreeMap;

// 6. Exclusive advisory file lock (auto-released & channel closed on exit)
try (AdvisoryFileLock lock = SystemIoKit.tryFileLock(Path.of("/var/app/job.lock"), "worker-1").orElseThrow();
     FileRingBuffer ipc = SystemIoKit.openRingBuffer(Path.of("/var/app/events.ring"), 4096);
     RollingFileAppender log = SystemIoKit.openRollingLog(
             RollingFileConfig.compressed(Path.of("/var/app/logs/app.log"), 10 * 1024 * 1024, 5))) {

    // 7. Write & read framed messages via file-backed ring buffer IPC
    ipc.writeUtf8("snapshot-ready");
    String msg = ipc.readUtf8().orElseThrow();

    // 8. Store deduplicated artifact in SHA-256 Content-Addressed Blob Store
    ContentAddressedBlobStore cas = SystemIoKit.openBlobStore(Path.of("/var/app/blobs"));
    String sha256 = cas.putUtf8("immutable-payload");
    boolean intact = cas.verify(sha256);

    // 9. Flush sorted memtable to SSTable & binary-search lookup
    SortedMap<String, byte[]> memtable = new TreeMap<>();
    memtable.put("artifact:latest", sha256.getBytes(StandardCharsets.UTF_8));
    memtable.put("artifact:obsolete", SstableWriter.TOMBSTONE);
    Path sst = Path.of("/var/app/lsm/segment-001.sst");
    SystemIoKit.flushSstable(memtable, sst);

    try (SstableReader reader = SystemIoKit.openSstable(sst)) {
        String latest = reader.lookup("artifact:latest").valueAsUtf8().orElseThrow();
        log.appendLine("Verified " + msg + " -> " + latest + " (intact=" + intact + ")");
    }
}
```

## Standalone JAR Extraction Guide
Each skill can also be built and dropped into any Java 21 project as a standalone zero-dependency `.jar`:
```powershell
# Batch 1
.\gradlew.bat :modules:skill-sys-atomic-file-writer:jar
.\gradlew.bat :modules:skill-sys-wal-append-only-log:jar
.\gradlew.bat :modules:skill-sys-path-traversal-jail-guard:jar
.\gradlew.bat :modules:skill-sys-dotenv-file-parser-loader:jar
.\gradlew.bat :modules:skill-sys-cli-args-posix-parser:jar

# Batch 2
.\gradlew.bat :modules:skill-sys-file-lock-advisory-guard:jar
.\gradlew.bat :modules:skill-sys-mmap-ring-buffer-ipc:jar
.\gradlew.bat :modules:skill-sys-lsm-memtable-sstable-lite:jar
.\gradlew.bat :modules:skill-sys-content-addressed-blob-store:jar
.\gradlew.bat :modules:skill-sys-rolling-file-appender:jar
```
Built JAR artifacts are placed under `modules/<skill-name>/build/libs/<skill-name>-2.0.0.jar`.
