package com.msp.starter.systemio;

import com.msp.sys.atomicfile.AtomicWriteResult;
import com.msp.sys.casblob.ContentAddressedBlobStore;
import com.msp.sys.cliargs.CliParseResult;
import com.msp.sys.cliargs.PosixCliParser;
import com.msp.sys.dotenv.DotenvDocument;
import com.msp.sys.filelock.AdvisoryFileLock;
import com.msp.sys.mmapring.FileRingBuffer;
import com.msp.sys.pathjail.PathJailGuard;
import com.msp.sys.pathjail.PathTraversalException;
import com.msp.sys.rollingfile.RollingFileAppender;
import com.msp.sys.rollingfile.RollingFileConfig;
import com.msp.sys.sstable.SstableEntry;
import com.msp.sys.sstable.SstableReader;
import com.msp.sys.sstable.SstableWriter;
import com.msp.sys.wal.WalRecord;
import com.msp.sys.wal.WriteAheadLog;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.zip.GZIPInputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SystemIoKitTest {

    @Test
    void atomicFileWriteViaFacade(@TempDir Path tempDir) throws IOException {
        Path config = tempDir.resolve("etc/service.conf");
        AtomicWriteResult result = SystemIoKit.writeAtomically(config, "mode=production\n");

        assertEquals(16, result.bytesWritten());
        assertEquals("mode=production\n", Files.readString(config, StandardCharsets.UTF_8));
    }

    @Test
    void walAppendRecoveryAndReplayViaFacade(@TempDir Path tempDir) throws IOException {
        Path walFile = tempDir.resolve("storage/events.wal");

        try (WriteAheadLog wal = SystemIoKit.openWal(walFile)) {
            assertEquals(1, wal.appendUtf8("CREATE user=1"));
            assertEquals(2, wal.appendUtf8("GRANT user=1 role=admin"));
        }

        // Append corrupted partial tail bytes
        Files.write(walFile, new byte[]{0x01, 0x02, 0x03, 0x04}, StandardOpenOption.APPEND);

        try (WriteAheadLog recovered = SystemIoKit.openWal(walFile)) {
            assertTrue(recovered.recoveryReport().corruptionDetected());
            assertEquals(4, recovered.recoveryReport().truncatedBytes());
            List<WalRecord> records = recovered.readAll();
            assertEquals(2, records.size());
            assertEquals("GRANT user=1 role=admin", records.get(1).payloadAsUtf8());
        }
    }

    @Test
    void pathJailGuardViaFacade(@TempDir Path tempDir) throws IOException {
        PathJailGuard jail = SystemIoKit.createPathJail(tempDir);

        Path safe = SystemIoKit.resolveSafePath(tempDir, "uploads/report.csv");
        assertEquals(jail.root().resolve("uploads").resolve("report.csv"), safe);
        assertThrows(PathTraversalException.class, () -> jail.resolve("../../etc/shadow"));
        assertThrows(PathTraversalException.class, () -> jail.resolve("file\0.txt"));
    }

    @Test
    void dotenvParsingAndFileLoadingViaFacade(@TempDir Path tempDir) throws IOException {
        Path envFile = tempDir.resolve(".env");
        SystemIoKit.writeAtomically(envFile, """
                export SERVICE_HOST=127.0.0.1
                SERVICE_PORT=8080
                BASE_URL="http://${SERVICE_HOST}:${SERVICE_PORT}/${API_VER:-v1}"
                """);

        DotenvDocument doc = SystemIoKit.loadDotenvFile(envFile, Map.of("API_VER", "v2"));

        assertEquals("127.0.0.1", doc.get("SERVICE_HOST"));
        assertEquals(8080, doc.getInt("SERVICE_PORT", 0));
        assertEquals("http://127.0.0.1:8080/v2", doc.get("BASE_URL"));
    }

    @Test
    void posixCliParsingViaFacade() {
        CliParseResult quick = SystemIoKit.parseCliArgs("--config=.env", "-vf", "--", "--raw-arg");
        assertEquals(Optional.of(".env"), quick.option("config"));
        assertTrue(quick.hasFlag("v"));
        assertTrue(quick.hasFlag("f"));
        assertEquals(List.of("--raw-arg"), quick.positionals());
    }

    @Test
    void endToEndCliConfigJailAtomicSaveAndWalAuditPipeline(@TempDir Path tempDir) throws IOException {
        // 1. Parse CLI arguments for a server bootstrap subcommand
        PosixCliParser parser = SystemIoKit.cliParserBuilder()
                .subcommands("init", "serve")
                .option("env-file", 'e', ".env", "Relative .env file inside workspace")
                .option("wal-file", 'w', "data/audit.wal", "Relative WAL path")
                .flag("strict", 's', "Strict mode")
                .allowUnknownOptions(false)
                .build();

        CliParseResult cli = parser.parseArgs("serve", "-s", "--env-file", "config/prod.env");
        assertEquals(Optional.of("serve"), cli.subcommand());
        assertTrue(cli.hasFlag("strict"));

        // 2. Confine all paths inside workspace jail
        PathJailGuard jail = SystemIoKit.createPathJail(tempDir);
        Path envPath = jail.resolve(cli.optionOrDefault("env-file", ".env"));
        Path walPath = jail.resolve(cli.optionOrDefault("wal-file", "data/audit.wal"));

        // 3. Atomically write .env file and load it back
        SystemIoKit.writeAtomically(envPath, """
                # Production config
                APP_ENV=prod
                DB_POOL=${POOL_SIZE:-16}
                """);
        DotenvDocument env = SystemIoKit.loadDotenvFile(envPath);
        assertEquals("prod", env.get("APP_ENV"));
        assertEquals(16, env.getInt("DB_POOL", 4));

        // 4. Record startup event in WAL and verify replay
        try (WriteAheadLog wal = SystemIoKit.openWal(walPath)) {
            long seq = wal.appendUtf8("BOOT subcommand=" + cli.subcommand().orElse("") + " env=" + env.get("APP_ENV"));
            assertEquals(1, seq);
            assertEquals("BOOT subcommand=serve env=prod", wal.readAll().get(0).payloadAsUtf8());
        }
    }

    // -------------------------------------------------------------------------
    // Batch 2 Integration Tests
    // -------------------------------------------------------------------------

    @Test
    void advisoryFileLockGuardViaFacade(@TempDir Path tempDir) throws IOException {
        Path lockFile = tempDir.resolve("locks/compaction.lock");

        try (AdvisoryFileLock lock = SystemIoKit.tryFileLock(lockFile, "compactor-1").orElseThrow()) {
            assertTrue(lock.isValid());
            assertTrue(SystemIoKit.tryFileLock(lockFile, "compactor-2").isEmpty());
        }

        try (AdvisoryFileLock reacquired = SystemIoKit.acquireFileLock(lockFile, Duration.ofSeconds(1))) {
            assertTrue(reacquired.isValid());
        }
    }

    @Test
    void fileRingBufferIpcViaFacade(@TempDir Path tempDir) throws IOException {
        Path ringFile = tempDir.resolve("ipc/events.ring");

        try (FileRingBuffer writer = SystemIoKit.openRingBuffer(ringFile, 48);
             FileRingBuffer reader = SystemIoKit.openExistingRingBuffer(ringFile)) {
            assertTrue(writer.writeUtf8("job-101"));
            assertTrue(writer.writeUtf8("job-102"));
            assertEquals(Optional.of("job-101"), reader.readUtf8());
            assertEquals(Optional.of("job-102"), reader.readUtf8());
            assertEquals(0, reader.available());
        }
    }

    @Test
    void lsmSstableFlushLookupAndRangeScanViaFacade(@TempDir Path tempDir) throws IOException {
        Path sstFile = tempDir.resolve("lsm/segment-01.sst");
        SortedMap<String, byte[]> memtable = new TreeMap<>();
        memtable.put("k1", "v1".getBytes(StandardCharsets.UTF_8));
        memtable.put("k2", SstableWriter.TOMBSTONE);
        memtable.put("k3", "v3".getBytes(StandardCharsets.UTF_8));

        SystemIoKit.flushSstable(memtable, sstFile, 2);

        try (SstableReader reader = SystemIoKit.openSstable(sstFile)) {
            assertEquals(Optional.of("v1"), reader.lookup("k1").valueAsUtf8());
            assertTrue(reader.lookup("k2").isTombstone());
            List<SstableEntry> live = reader.rangeScan("k1", "k4");
            assertEquals(2, live.size());
            assertEquals("k3", live.get(1).key());
        }
    }

    @Test
    void contentAddressedBlobStoreViaFacade(@TempDir Path tempDir) throws IOException {
        ContentAddressedBlobStore store = SystemIoKit.openBlobStore(tempDir.resolve("cas"));
        String hash = store.putUtf8("artifact-payload");
        assertEquals(hash, store.putUtf8("artifact-payload")); // deduplicated
        assertTrue(store.verify(hash));
        assertEquals("artifact-payload", new String(store.get(hash).orElseThrow(), StandardCharsets.UTF_8));
        assertTrue(store.delete(hash));
        assertFalse(store.exists(hash));
    }

    @Test
    void rollingFileAppenderWithGzipViaFacade(@TempDir Path tempDir) throws IOException {
        Path logFile = tempDir.resolve("logs/app.log");
        RollingFileConfig config = RollingFileConfig.compressed(logFile, 16, 2);

        try (RollingFileAppender log = SystemIoKit.openRollingLog(config)) {
            log.appendLine("event-0001"); // 11 bytes
            log.appendLine("event-0002"); // rotates event-0001 -> app.log.1.gz
            assertEquals(1L, log.rotationCount());
        }

        assertEquals("event-0002\n", Files.readString(logFile, StandardCharsets.UTF_8));
        try (GZIPInputStream gz = new GZIPInputStream(Files.newInputStream(tempDir.resolve("logs/app.log.1.gz")))) {
            assertEquals("event-0001\n", new String(gz.readAllBytes(), StandardCharsets.UTF_8));
        }
    }

    @Test
    void endToEndBatch2StorageAndIpcPipeline(@TempDir Path tempDir) throws IOException {
        // 1. Guard compaction pipeline with an advisory file lock
        try (AdvisoryFileLock lock = SystemIoKit.tryFileLock(tempDir.resolve("pipeline.lock"), "ingestor").orElseThrow();
             FileRingBuffer ipc = SystemIoKit.openRingBuffer(tempDir.resolve("ingest.ring"), 256);
             RollingFileAppender audit = SystemIoKit.openRollingLog(tempDir.resolve("audit.log"), 64, 2)) {

            assertTrue(lock.isValid());
            ContentAddressedBlobStore cas = SystemIoKit.openBlobStore(tempDir.resolve("blobs"));

            // 2. Store blobs in CAS and push their hashes through the ring buffer
            String h1 = cas.putUtf8("payload-alpha");
            String h2 = cas.putUtf8("payload-beta");
            assertTrue(ipc.writeUtf8("doc:1=" + h1));
            assertTrue(ipc.writeUtf8("doc:2=" + h2));

            // 3. Drain ring buffer into a sorted memtable and flush to an SSTable
            SortedMap<String, byte[]> memtable = new TreeMap<>();
            while (!ipc.isEmpty()) {
                String msg = ipc.readUtf8().orElseThrow();
                String[] parts = msg.split("=", 2);
                memtable.put(parts[0], parts[1].getBytes(StandardCharsets.UTF_8));
                audit.appendLine("INDEXED " + parts[0] + " -> " + parts[1].substring(0, 8));
            }
            Path sst = tempDir.resolve("index.sst");
            SystemIoKit.flushSstable(memtable, sst);

            // 4. Query SSTable and verify referenced blob in CAS
            try (SstableReader reader = SystemIoKit.openSstable(sst)) {
                String resolvedHash = reader.lookup("doc:2").valueAsUtf8().orElseThrow();
                assertEquals(h2, resolvedHash);
                assertTrue(cas.verify(resolvedHash));
            }
        }
    }
}
