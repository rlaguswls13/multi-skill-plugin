# 💾 starter-system-io

> **System, OS Process, File I/O & Storage Starter Bundle — Atomic File Writer, CRC32 Write-Ahead Log (WAL), Path Traversal Jail Guard, `.env` Parser, and POSIX CLI Args Parser**

Zero-dependency Java 21 domain starter aggregating 5 single-purpose system & file I/O modules behind the unified `SystemIoKit` facade.

## Included Modules
- `skill-sys-atomic-file-writer` — Crash-safe atomic file writer (sibling temp file + `FileChannel.force(true)` + `ATOMIC_MOVE` with fallback)
- `skill-sys-wal-append-only-log` — Append-only Write-Ahead Log (WAL) with per-record CRC32 checksums, sequential replay, and corrupted tail truncation recovery
- `skill-sys-path-traversal-jail-guard` — Chroot-style path traversal guard blocking `../`, NUL bytes, absolute/drive paths, and symlink escapes
- `skill-sys-dotenv-file-parser-loader` — `.env` file parser supporting comments (`#`), single/double quotes, multiline values, `export KEY=VAL`, and `${VAR:-default}` interpolation
- `skill-sys-cli-args-posix-parser` — POSIX/GNU CLI argument parser supporting `--key=value`, `--flag`, `-abc` bundled flags, `--` positional separator, and subcommands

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

## Standalone JAR Extraction Guide
Each skill can also be built and dropped into any Java 21 project as a standalone zero-dependency `.jar`:
```powershell
.\gradlew.bat :modules:skill-sys-atomic-file-writer:jar
.\gradlew.bat :modules:skill-sys-wal-append-only-log:jar
.\gradlew.bat :modules:skill-sys-path-traversal-jail-guard:jar
.\gradlew.bat :modules:skill-sys-dotenv-file-parser-loader:jar
.\gradlew.bat :modules:skill-sys-cli-args-posix-parser:jar
```
Built JAR artifacts are placed under `modules/<skill-name>/build/libs/<skill-name>-2.0.0.jar`.
