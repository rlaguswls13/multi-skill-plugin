# 💾 starter-system-io

> **System, OS Process, File I/O & Storage Starter Bundle (15 Skills) — Atomic File Writer, CRC32 WAL, Path Jail Guard, `.env` Parser, POSIX CLI Args Parser, Advisory File Lock, File Ring Buffer IPC, LSM SSTable Lite, SHA-256 CAS Blob Store, Rolling File Appender, Tail `-f` Log Follower, Reverse Line Reader, External Merge Sorter, Directory Tree Diff Sync, and Duplicate File Finder**

Zero-dependency Java 21 domain starter aggregating 15 single-purpose system & file I/O modules behind the unified `SystemIoKit` facade.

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

### Batch 3
- `skill-sys-tail-f-log-follower` — Rotation-aware (`fileKey`/inode & truncation) real-time `tail -f` log follower supporting incremental `pollNewLines()` and background `AutoCloseable` streaming
- `skill-sys-reverse-line-file-reader` — Large-file reverse line streaming reader via `SeekableByteChannel` with configurable chunking, UTF-8, LF/CRLF, and `tail(n)`
- `skill-sys-external-merge-sorter` — K-Way external merge sorter splitting larger-than-memory text files into sorted temporary runs, merging via `PriorityQueue`, and guaranteeing temp run cleanup
- `skill-sys-directory-tree-diff-sync` — Directory tree diff & incremental sync planner comparing normalized relative paths, size, mtime, and SHA-256 content hashes with optional `apply` executor
- `skill-sys-duplicate-file-finder` — High-speed 3-stage duplicate file finder (file size -> partial head/tail SHA-256 -> full SHA-256) reporting duplicate groups and reclaimable bytes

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

### Batch 3 Quick Start (Tail `-f`, Reverse Reader, External Sort, Dir Sync & Duplicate Finder)
```java
import com.msp.starter.systemio.SystemIoKit;
import com.msp.sys.dedup.DuplicateScanReport;
import com.msp.sys.dirsync.SyncPlan;
import com.msp.sys.extsort.ExternalSortConfig;
import com.msp.sys.extsort.ExternalSortResult;
import com.msp.sys.tailf.TailFLogFollower;

import java.nio.file.Path;
import java.util.List;

// 11. Rotation-aware real-time tail -f log follower
try (TailFLogFollower follower = SystemIoKit.openTailFollower(Path.of("/var/log/app.log"))) {
    List<String> freshLines = follower.pollNewLines();
}

// 12. Read last N lines from a multi-GB log file backwards without loading it into memory
List<String> last50 = SystemIoKit.tailLastLines(Path.of("/var/log/app.log"), 50);

// 13. K-Way external merge sort for larger-than-memory text files
ExternalSortResult sorted = SystemIoKit.externalSort(
        Path.of("/var/data/raw-events.log"),
        Path.of("/var/data/sorted-events.log"),
        ExternalSortConfig.builder().maxChunkBytes(8 * 1024 * 1024).deduplicate(true).build());

// 14. Incremental directory tree diff & sync (SHA-256 / mtime / hybrid)
SyncPlan plan = SystemIoKit.planDirectorySync(Path.of("/var/data/primary"), Path.of("/var/data/mirror"));
if (plan.hasChanges()) {
    SystemIoKit.applyDirectorySync(plan);
}

// 15. 3-stage high-speed duplicate file scan (size -> partial hash -> full SHA-256)
DuplicateScanReport dups = SystemIoKit.findDuplicateFiles(Path.of("/var/data"));
System.out.println("Reclaimable bytes: " + dups.totalReclaimableBytes());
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

# Batch 3
.\gradlew.bat :modules:skill-sys-tail-f-log-follower:jar
.\gradlew.bat :modules:skill-sys-reverse-line-file-reader:jar
.\gradlew.bat :modules:skill-sys-external-merge-sorter:jar
.\gradlew.bat :modules:skill-sys-directory-tree-diff-sync:jar
.\gradlew.bat :modules:skill-sys-duplicate-file-finder:jar
```
Built JAR artifacts are placed under `modules/<skill-name>/build/libs/<skill-name>-2.0.0.jar`.


---

## Batch 4 Extended Modules (16–20 — Total 20 Modules)
- `skill-sys-gitignore-path-filter` (`com.msp.sys.gitignore`) — `.gitignore` rule parser & path matcher (`*`, `**`, `!`, `/`)
- `skill-sys-file-glob-walker-parallel` (`com.msp.sys.globwalker`) — Virtual-Thread parallel directory glob walker
- `skill-sys-filename-cross-os-sanitizer` (`com.msp.sys.filenamesanitizer`) — Cross-OS safe filename sanitizer (Windows reserved names, UTF-8 byte cap)
- `skill-sys-disk-quota-watcher` (`com.msp.sys.diskquota`) — Directory tree disk usage quota watcher (`OK`/`WARNING`/`CRITICAL`)
- `skill-sys-temp-workspace-reaper` (`com.msp.sys.tempreaper`) — TTL-based expired temporary workspace reaper with dry-run


---

## Batch 5 확장 모듈 (+5개 → 총 25모듈 통합)

| # | 모듈명 | 핵심 클래스 | 주요 기능 |
| :---: | --- | --- | --- |
| 21 | `skill-sys-zip-slip-safe-extractor` | `ZipSlipSafeExtractor` | Zip Slip 경로 탈출 및 Zip Bomb 크기 제한 방어 압축 해제기 |
| 22 | `skill-sys-jar-manifest-classpath-reader` | `JarManifestReader` | JAR `MANIFEST.MF` 메타데이터·Class-Path 리더 |
| 23 | `skill-sys-classpath-resource-scanner` | `ClasspathResourceScanner` | 디렉터리/JAR 기반 클래스패스 리소스 스캐너 |
| 24 | `skill-sys-proc-cpu-mem-sampler` | `ProcessCpuMemSampler` | JVM/OS 프로세스 CPU 및 힙/논힙 메모리 스냅샷 샘플러 |
| 25 | `skill-sys-jvm-gc-pause-monitor` | `JvmGcPauseMonitor` | `GarbageCollectorMXBean` 기반 GC 횟수·정지 시간 델타 모니터 |


## Batch 6 추가 모듈 (총 30개 모듈)
- `skill-sys-jvm-metaspace-direct-mem`: JMX 기반 Metaspace 및 Direct/Mapped BufferPool 오프힙 프로브 (`SystemIoKit.sampleOffHeapMemory()`)
- `skill-sys-jvm-flag-args-inspector`: `-Xmx`/`-Xms`/`-D`/`-XX` JVM 실행 인자 파서 (`SystemIoKit.parseJvmArgs()`)
- `skill-sys-os-distro-arch-detector`: 정규화 OS 계열·CPU 아키텍처 및 `/etc/os-release` 감지기 (`SystemIoKit.detectHostPlatform()`)
- `skill-sys-shell-command-escaper`: POSIX sh / PowerShell / Windows CMD 인젝션 방지 이스케이퍼 (`SystemIoKit.escapeShellArg()`)
- `skill-sys-process-supervisor-restart`: 슬라이딩 크래시 윈도우·지수 백오프 프로세스 슈퍼바이저 (`SystemIoKit.newProcessSupervisorPolicy()`)

## Batch 7 Expansion (Modules #31–#35)
- `skill-sys-process-output-ring-capture`: `SystemIoKit.newOutputRingCapture(cap)` — OOM 방지 최대 N바이트 stdout/stderr 링버퍼 캡처기
- `skill-sys-stdin-tty-prompt-helper`: `SystemIoKit.newTtyPrompt(in, out)` — CLI 대화형 프롬프트·확인·비밀번호 마스킹 유틸
- `skill-sys-cli-progress-bar-renderer`: `SystemIoKit.renderCliProgressBar(...)` — 터미널 진행률 바·스피너·ETA 렌더러
- `skill-sys-cli-tree-visualizer`: `SystemIoKit.renderCliTree(root, style)` — 디렉터리/의존성 트리 ASCII/Unicode 박스 드로잉 렌더러
- `skill-sys-cli-diff-side-by-side`: `SystemIoKit.renderSideBySideDiff(...)` — 터미널 좌우 분할(Side-by-Side) 컬러 텍스트 Diff 뷰어


## Batch 8 Expansion (Modules #36–#40)
- `skill-sys-file-encoding-bom-converter`: `SystemIoKit.stripEncodingBom(...)` — UTF-8/UTF-16 BOM 감지·제거 및 인코딩 변환기
- `skill-sys-line-ending-crlf-lf-normalizer`: `SystemIoKit.normalizeLineEndings(...)` — CRLF/LF/CR 줄바꿈 감지 및 일괄 정규화기
- `skill-sys-binary-file-patch-bsdiff`: `SystemIoKit.diffBinaryPatch(...)` — 바이너리 파일 델타 패치(COPY/INSERT) 생성·적용 엔진
- `skill-sys-checksum-manifest-sha256sum`: `SystemIoKit.generateSha256Manifest(...)` — `sha256sum` 호환 체크섬 매니페스트 생성·일괄 검증기
- `skill-sys-sparse-file-zero-puncher`: `SystemIoKit.scanSparseZeros(...)` — 연속 0바이트 홀 압축/복원 희소 파일 청크 스캐너

## Batch 9 Expansion (Modules #41–#45)
- `skill-sys-file-descriptor-limit-probe`: `SystemIoKit.probeFileDescriptorLimit(...)` — 열린 파일 디스크립터 수 및 ulimit 임계치 경고 프로버
- `skill-sys-network-interface-inventory`: `SystemIoKit.collectNetworkInterfaces()` — 로컬 NIC IPv4/IPv6/MAC/MTU/루프백 인벤토리 수집기
- `skill-sys-shutdown-hook-ordered-runner`: `SystemIoKit.newOrderedShutdownRunner()` — 우선순위(Order) 기반 순차 실행 JVM 종료 훅 매니저
- `skill-sys-signal-safe-reload-trigger`: `SystemIoKit.newFileReloadTrigger(...)` — 설정 파일 내용 해시 변경 감지 핫 리로드 트리거
- `skill-sys-daemon-heartbeat-file-touch`: `SystemIoKit.newHeartbeatFileToucher(...)` — K8s `livenessProbe`용 헬스 파일 주기적 갱신·신선도 검증기

## Batch 10 Expansion (Modules #46–#50 — 50 Modules Complete)
- `skill-sys-pipe-tee-multiplex-stream`: `SystemIoKit.teeCopyStream(...)` — 다중 OutputStream 동시 미러링 Tee 스트림
- `skill-sys-counting-digest-stream`: `SystemIoKit.digestStream(...)` — 단일 패스 바이트 카운터 및 SHA-256/512 다이제스트 스트림
- `skill-sys-chunked-file-upload-assembler`: `SystemIoKit.newChunkedUploadAssembler(...)` — 비순차 분할 업로드 조립·무결성 검증기
- `skill-sys-archive-tar-writer-ustar`: `SystemIoKit.writeUstarArchive(...)` — POSIX USTAR 512바이트 블록 TAR 아카이브 라이터/리더
- `skill-sys-env-secret-file-resolver`: `SystemIoKit.newEnvSecretResolver(...)` — Docker/K8s `*_FILE` 마운트 시크릿 우선 리졸버
