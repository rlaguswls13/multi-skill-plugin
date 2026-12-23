package com.msp.starter.systemio;

import com.msp.sys.atomicfile.AtomicWriteResult;
import com.msp.sys.casblob.ContentAddressedBlobStore;
import com.msp.sys.cliargs.CliParseResult;
import com.msp.sys.cliargs.PosixCliParser;
import com.msp.sys.dedup.DuplicateScanReport;
import com.msp.sys.dirsync.SyncApplyResult;
import com.msp.sys.dirsync.SyncPlan;
import com.msp.sys.dotenv.DotenvDocument;
import com.msp.sys.extsort.ExternalSortConfig;
import com.msp.sys.extsort.ExternalSortResult;
import com.msp.sys.filelock.AdvisoryFileLock;
import com.msp.sys.mmapring.FileRingBuffer;
import com.msp.sys.pathjail.PathJailGuard;
import com.msp.sys.pathjail.PathTraversalException;
import com.msp.sys.reversereader.ReverseLineFileReader;
import com.msp.sys.rollingfile.RollingFileAppender;
import com.msp.sys.rollingfile.RollingFileConfig;
import com.msp.sys.sstable.SstableEntry;
import com.msp.sys.sstable.SstableReader;
import com.msp.sys.sstable.SstableWriter;
import com.msp.sys.tailf.TailFLogFollower;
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

    // -------------------------------------------------------------------------
    // Batch 3 Integration Tests
    // -------------------------------------------------------------------------

    @Test
    void tailFLogFollowerViaFacade(@TempDir Path tempDir) throws IOException {
        Path log = tempDir.resolve("live.log");
        Files.writeString(log, "boot-1\n", StandardCharsets.UTF_8);

        try (TailFLogFollower follower = SystemIoKit.openTailFollowerFromStart(log)) {
            assertEquals(List.of("boot-1"), follower.pollNewLines());

            Files.writeString(log, "boot-2\n", StandardCharsets.UTF_8, StandardOpenOption.APPEND);
            assertEquals(List.of("boot-2"), follower.pollNewLines());

            // Simulate copytruncate rotation
            Files.writeString(log, "new\n", StandardCharsets.UTF_8, StandardOpenOption.TRUNCATE_EXISTING);
            assertEquals(List.of("new"), follower.pollNewLines());
            assertEquals(1L, follower.rotationCount());
        }
    }

    @Test
    void reverseLineFileReaderAndTailViaFacade(@TempDir Path tempDir) throws IOException {
        Path log = tempDir.resolve("access.log");
        Files.writeString(log, "row-1\nrow-2\nrow-3\nrow-4\n", StandardCharsets.UTF_8);

        assertEquals(List.of("row-3", "row-4"), SystemIoKit.tailLastLines(log, 2));

        try (ReverseLineFileReader reader = SystemIoKit.openReverseLineReader(log, 8)) {
            assertEquals("row-4", reader.readLine());
            assertEquals("row-3", reader.readLine());
        }
    }

    @Test
    void externalMergeSorterViaFacade(@TempDir Path tempDir) throws IOException {
        Path input = tempDir.resolve("unsorted.log");
        Path output = tempDir.resolve("sorted.log");
        Files.write(input, List.of("delta", "alpha", "charlie", "bravo", "alpha"), StandardCharsets.UTF_8);

        ExternalSortConfig config = ExternalSortConfig.builder()
                .maxLinesPerChunk(2)
                .deduplicate(true)
                .build();

        ExternalSortResult result = SystemIoKit.externalSort(input, output, config);
        assertEquals(5L, result.totalInputLines());
        assertEquals(4L, result.totalOutputLines());
        assertEquals(3, result.runCount());
        assertEquals(List.of("alpha", "bravo", "charlie", "delta"), Files.readAllLines(output, StandardCharsets.UTF_8));
    }

    @Test
    void directoryTreeDiffSyncViaFacade(@TempDir Path tempDir) throws IOException {
        Path src = tempDir.resolve("source");
        Path tgt = tempDir.resolve("mirror");
        Files.createDirectories(src.resolve("sub"));
        Files.writeString(src.resolve("sub/a.txt"), "hello-v2", StandardCharsets.UTF_8);

        SyncPlan plan = SystemIoKit.planDirectorySync(src, tgt);
        assertTrue(plan.hasChanges());
        assertEquals(1, plan.added().size());

        SyncApplyResult applied = SystemIoKit.applyDirectorySync(plan);
        assertEquals(1, applied.filesAdded());
        assertEquals("hello-v2", Files.readString(tgt.resolve("sub/a.txt"), StandardCharsets.UTF_8));
        assertFalse(SystemIoKit.planDirectorySync(src, tgt).hasChanges());
    }

    @Test
    void duplicateFileFinderViaFacade(@TempDir Path tempDir) throws IOException {
        Files.createDirectories(tempDir.resolve("dirA"));
        Files.createDirectories(tempDir.resolve("dirB"));
        Files.writeString(tempDir.resolve("dirA/data.bin"), "identical-blob-content", StandardCharsets.UTF_8);
        Files.writeString(tempDir.resolve("dirB/copy.bin"), "identical-blob-content", StandardCharsets.UTF_8);
        Files.writeString(tempDir.resolve("dirA/other.bin"), "distinct", StandardCharsets.UTF_8);

        DuplicateScanReport report = SystemIoKit.findDuplicateFiles(tempDir);
        assertTrue(report.hasDuplicates());
        assertEquals(1, report.duplicateGroups().size());
        assertEquals(22L, report.totalReclaimableBytes());
    }

    @Test
    void endToEndBatch3LogIngestionSortSyncAndDedupPipeline(@TempDir Path tempDir) throws IOException {
        Path primaryDir = tempDir.resolve("primary");
        Path backupDir = tempDir.resolve("backup");
        Files.createDirectories(primaryDir);

        Path liveLog = primaryDir.resolve("events.log");
        Files.writeString(liveLog, "2026-01-03 WARN disk\n2026-01-01 INFO boot\n", StandardCharsets.UTF_8);

        // 1. Follow live log and append one more event
        try (TailFLogFollower follower = SystemIoKit.openTailFollowerFromStart(liveLog)) {
            assertEquals(2, follower.pollNewLines().size());
            Files.writeString(liveLog, "2026-01-02 ERROR timeout\n", StandardCharsets.UTF_8, StandardOpenOption.APPEND);
            assertEquals(List.of("2026-01-02 ERROR timeout"), follower.pollNewLines());
        }

        // 2. Externally sort the log chronologically into primary/events-sorted.log
        Path sortedLog = primaryDir.resolve("events-sorted.log");
        ExternalSortResult sortResult = SystemIoKit.externalSort(
                liveLog,
                sortedLog,
                ExternalSortConfig.builder().maxLinesPerChunk(2).build()
        );
        assertEquals(3L, sortResult.totalOutputLines());

        // 3. Read the most recent entry from the sorted log using ReverseLineFileReader
        assertEquals(List.of("2026-01-03 WARN disk"), SystemIoKit.tailLastLines(sortedLog, 1));

        // 4. Sync primary -> backup incrementally
        SyncPlan syncPlan = SystemIoKit.planDirectorySync(primaryDir, backupDir);
        assertEquals(2, syncPlan.added().size());
        SystemIoKit.applyDirectorySync(syncPlan);

        // 5. Scan both trees for duplicates (both events.log and events-sorted.log are mirrored!)
        DuplicateScanReport dedupReport = SystemIoKit.findDuplicateFiles(tempDir);
        assertEquals(2, dedupReport.duplicateGroups().size());
        assertEquals(2, dedupReport.totalDuplicateFiles());
    }

    @Test
    void batch4SystemIoSkillsThroughFacade(@TempDir Path tempDir) throws IOException {
        assertTrue(SystemIoKit.parseGitignore("*.log\n").isIgnored("a.log", false));
        assertEquals("_CON.txt", SystemIoKit.sanitizeFilename("CON.txt"));

        Files.writeString(tempDir.resolve("a.txt"), "hello", StandardCharsets.UTF_8);
        assertEquals(1, SystemIoKit.walkGlobParallel(tempDir, "*.txt").size());
        assertEquals(com.msp.sys.diskquota.DiskQuotaWatcher.QuotaLevel.OK,
                SystemIoKit.inspectDiskQuota(tempDir, 1024, 0.7, 0.9).level());
        assertTrue(SystemIoKit.reapTempWorkspace(tempDir, java.time.Duration.ofHours(1), true).matchedEntries().isEmpty());
    }

    @Test
    void batch5SystemIoSkillsThroughFacade(@TempDir Path tempDir) throws IOException {
        java.io.ByteArrayOutputStream baos = new java.io.ByteArrayOutputStream();
        try (java.util.zip.ZipOutputStream zos = new java.util.zip.ZipOutputStream(baos)) {
            zos.putNextEntry(new java.util.zip.ZipEntry("ok.txt"));
            zos.write("hi".getBytes(StandardCharsets.UTF_8));
            zos.closeEntry();
        }
        assertEquals(1, SystemIoKit.extractZipSafely(
                new java.io.ByteArrayInputStream(baos.toByteArray()), tempDir.resolve("out"), 5, 1024).size());

        assertEquals("MSP", SystemIoKit.readManifestString("Manifest-Version: 1.0\r\nImplementation-Title: MSP\r\n\r\n")
                .implementationTitle());
        assertFalse(SystemIoKit.scanDirectoryResources(tempDir.resolve("out"), ".txt").isEmpty());
        assertTrue(SystemIoKit.sampleProcessResources().pid() > 0);
        assertTrue(SystemIoKit.newGcPauseMonitor().pollDelta().deltaCollections() >= 0);
    }

    @Test
    void batch6SystemIoSkillsThroughFacade() {
        assertTrue(SystemIoKit.sampleOffHeapMemory().totalOffHeapUsedBytes() > 0);
        assertEquals("2g", SystemIoKit.parseJvmArgs(List.of("-Xmx2g")).xmx());
        assertTrue(SystemIoKit.detectHostPlatform().osFamily()
                != com.msp.sys.osdetect.OsDistroArchDetector.OsFamily.UNKNOWN);
        assertEquals("'a b'", SystemIoKit.escapeShellArg("a b",
                com.msp.sys.shellescape.ShellCommandEscaper.ShellDialect.POSIX_SH));

        var sup = SystemIoKit.newProcessSupervisorPolicy(
                2, java.time.Duration.ofMinutes(1), java.time.Duration.ofSeconds(1),
                java.time.Duration.ofSeconds(5), java.time.Clock.systemUTC());
        assertEquals(com.msp.sys.procsup.ProcessSupervisorRestartPolicy.Action.RESTART, sup.onProcessCrash(1).action());
    }

    @Test
    void batch7SystemIoSkillsThroughFacade() throws IOException {
        var ring = SystemIoKit.newOutputRingCapture(4);
        ring.write("abcdef".getBytes(StandardCharsets.UTF_8));
        assertEquals("cdef", ring.snapshotUtf8());

        var prompt = SystemIoKit.newTtyPrompt(
                new java.io.BufferedReader(new java.io.StringReader("\n")),
                new java.io.PrintWriter(new java.io.StringWriter()));
        assertEquals("def", prompt.promptText("Name", "def"));

        assertTrue(SystemIoKit.renderCliProgressBar(5, 10, 10, java.time.Duration.ofSeconds(5)).contains("50.0%"));
        String tree = SystemIoKit.renderCliTree(
                new com.msp.sys.clitree.CliTreeVisualizer.TreeNode("r", List.of(
                        com.msp.sys.clitree.CliTreeVisualizer.TreeNode.leaf("a"))),
                com.msp.sys.clitree.CliTreeVisualizer.Style.ASCII);
        assertTrue(tree.contains("\\-- a"));
        assertTrue(SystemIoKit.renderSideBySideDiff("a", "b", 6, false).contains(" | "));
    }

    @Test
    void batch8SystemIoSkillsThroughFacade(@TempDir Path tempDir) throws IOException {
        byte[] bomData = new byte[]{(byte) 0xEF, (byte) 0xBB, (byte) 0xBF, 'o', 'k'};
        org.junit.jupiter.api.Assertions.assertArrayEquals("ok".getBytes(StandardCharsets.UTF_8), SystemIoKit.stripEncodingBom(bomData));

        assertEquals("a\nb\n", SystemIoKit.normalizeLineEndings("a\r\nb\r\n",
                com.msp.sys.eolnorm.LineEndingNormalizer.LineEnding.LF));

        byte[] src = "0123456789abcdef-OLD".getBytes(StandardCharsets.UTF_8);
        byte[] tgt = "0123456789abcdef-NEW".getBytes(StandardCharsets.UTF_8);
        var patch = SystemIoKit.diffBinaryPatch(src, tgt);
        org.junit.jupiter.api.Assertions.assertArrayEquals(tgt, com.msp.sys.binpatch.BinaryDeltaPatchEngine.apply(src, patch));

        Files.writeString(tempDir.resolve("f.txt"), "hello", StandardCharsets.UTF_8);
        String manifest = SystemIoKit.generateSha256Manifest(tempDir, List.of("f.txt"));
        assertTrue(com.msp.sys.sha256sum.ChecksumManifestSha256Sum.verify(tempDir, manifest).allValid());

        byte[] sparse = new byte[64];
        sparse[0] = 1;
        assertEquals(63L, SystemIoKit.scanSparseZeros(sparse, 16).zeroHoleBytes());
    }

    @Test
    void batch9SystemIoSkillsThroughFacade(@TempDir Path tempDir) throws Exception {
        org.junit.jupiter.api.Assertions.assertNotNull(SystemIoKit.probeFileDescriptorLimit(0.75, 0.90).status());
        assertFalse(SystemIoKit.collectNetworkInterfaces().isEmpty());

        var shutdown = SystemIoKit.newOrderedShutdownRunner().register("a", 1, () -> {});
        assertTrue(shutdown.runAll().get(0).succeeded());

        Path cfg = tempDir.resolve("cfg.ini");
        Files.writeString(cfg, "k=1", StandardCharsets.UTF_8);
        assertTrue(SystemIoKit.newFileReloadTrigger(cfg).pollAndTriggerIfChanged());

        var hb = SystemIoKit.newHeartbeatFileToucher(tempDir.resolve("hb"), java.time.Clock.systemUTC());
        hb.touch();
        assertTrue(hb.isHealthy(java.time.Duration.ofSeconds(30)));
    }

    @Test
    void batch10SystemIoSkillsThroughFacade(@TempDir Path tempDir) throws Exception {
        var s1 = new java.io.ByteArrayOutputStream();
        var s2 = new java.io.ByteArrayOutputStream();
        assertEquals(2L, SystemIoKit.teeCopyStream(new java.io.ByteArrayInputStream("ok".getBytes(StandardCharsets.UTF_8)), s1, s2));
        assertEquals(3L, SystemIoKit.digestStream(new java.io.ByteArrayInputStream("abc".getBytes(StandardCharsets.UTF_8)), "SHA-256").byteCount());

        var up = SystemIoKit.newChunkedUploadAssembler(tempDir.resolve("stg"), 1);
        up.acceptChunk(0, "hi".getBytes(StandardCharsets.UTF_8));
        assertEquals(2L, up.assemble(tempDir.resolve("out.txt"), null).totalBytes());

        byte[] tar = SystemIoKit.writeUstarArchive(List.of(
                new com.msp.sys.tarwriter.UstarTarArchiveWriter.TarEntry("a.txt", "x".getBytes(StandardCharsets.UTF_8), 0644)));
        assertEquals(1, com.msp.sys.tarwriter.UstarTarArchiveWriter.readArchive(tar).size());

        Path sec = tempDir.resolve("sec.txt");
        Files.writeString(sec, "tok\n", StandardCharsets.UTF_8);
        assertEquals("tok", SystemIoKit.newEnvSecretResolver(Map.of("K_FILE", sec.toString())).resolveRequired("K"));
    }
}
