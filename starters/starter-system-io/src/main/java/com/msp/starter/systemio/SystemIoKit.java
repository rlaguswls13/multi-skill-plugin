package com.msp.starter.systemio;

import com.msp.sys.atomicfile.AtomicFileWriter;
import com.msp.sys.atomicfile.AtomicWriteOptions;
import com.msp.sys.atomicfile.AtomicWriteResult;
import com.msp.sys.atomicfile.CheckedOutputStreamConsumer;
import com.msp.sys.casblob.ContentAddressedBlobStore;
import com.msp.sys.cliargs.CliParseResult;
import com.msp.sys.cliargs.PosixCliParser;
import com.msp.sys.dedup.DuplicateFileFinder;
import com.msp.sys.dedup.DuplicateFinderOptions;
import com.msp.sys.dedup.DuplicateScanReport;
import com.msp.sys.dirsync.DirectoryTreeDiffSync;
import com.msp.sys.dirsync.SyncApplyResult;
import com.msp.sys.dirsync.SyncOptions;
import com.msp.sys.dirsync.SyncPlan;
import com.msp.sys.dotenv.DotenvDocument;
import com.msp.sys.dotenv.DotenvParser;
import com.msp.sys.extsort.ExternalMergeSorter;
import com.msp.sys.extsort.ExternalSortConfig;
import com.msp.sys.extsort.ExternalSortResult;
import com.msp.sys.filelock.AdvisoryFileLock;
import com.msp.sys.filelock.AdvisoryFileLockGuard;
import com.msp.sys.mmapring.FileRingBuffer;
import com.msp.sys.pathjail.PathJailGuard;
import com.msp.sys.reversereader.ReverseLineFileReader;
import com.msp.sys.rollingfile.RollingFileAppender;
import com.msp.sys.rollingfile.RollingFileConfig;
import com.msp.sys.sstable.SstableMetadata;
import com.msp.sys.sstable.SstableReader;
import com.msp.sys.sstable.SstableWriter;
import com.msp.sys.tailf.TailFConfig;
import com.msp.sys.tailf.TailFLogFollower;
import com.msp.sys.wal.WriteAheadLog;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.SortedMap;

/**
 * Unified Facade Kit for the {@code starter-system-io} domain bundle (Group G10).
 *
 * <p>Aggregates 15 zero-dependency Java 21 System &amp; File I/O skills:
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
 *   <li>{@link TailFLogFollower} — Rotation-aware real-time {@code tail -f} log follower</li>
 *   <li>{@link ReverseLineFileReader} — Large-file reverse line streaming reader &amp; {@code tail(n)}</li>
 *   <li>{@link ExternalMergeSorter} — K-Way external merge sorter for larger-than-memory text files</li>
 *   <li>{@link DirectoryTreeDiffSync} — Directory tree diff &amp; incremental sync planner/executor</li>
 *   <li>{@link DuplicateFileFinder} — 3-stage (size -&gt; partial hash -&gt; full SHA-256) duplicate file finder</li>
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

    // -------------------------------------------------------------------------
    // 11. Rotation-Aware Tail -f Log Follower
    // -------------------------------------------------------------------------

    public static TailFLogFollower openTailFollower(Path logFile) throws IOException {
        return TailFLogFollower.openFromEnd(logFile);
    }

    public static TailFLogFollower openTailFollowerFromStart(Path logFile) throws IOException {
        return TailFLogFollower.openFromStart(logFile);
    }

    public static TailFLogFollower openTailFollower(TailFConfig config) throws IOException {
        return TailFLogFollower.open(config);
    }

    // -------------------------------------------------------------------------
    // 12. Reverse Line File Reader
    // -------------------------------------------------------------------------

    public static ReverseLineFileReader openReverseLineReader(Path file) throws IOException {
        return ReverseLineFileReader.open(file);
    }

    public static ReverseLineFileReader openReverseLineReader(Path file, int chunkSizeBytes) throws IOException {
        return ReverseLineFileReader.open(file, chunkSizeBytes);
    }

    public static List<String> tailLastLines(Path file, int maxLines) throws IOException {
        return ReverseLineFileReader.tail(file, maxLines);
    }

    // -------------------------------------------------------------------------
    // 13. K-Way External Merge Sorter
    // -------------------------------------------------------------------------

    public static ExternalSortResult externalSort(Path inputFile, Path outputFile) throws IOException {
        return ExternalMergeSorter.sort(inputFile, outputFile);
    }

    public static ExternalSortResult externalSort(Path inputFile, Path outputFile, ExternalSortConfig config)
            throws IOException {
        return ExternalMergeSorter.sort(inputFile, outputFile, config);
    }

    // -------------------------------------------------------------------------
    // 14. Directory Tree Diff & Incremental Sync
    // -------------------------------------------------------------------------

    public static SyncPlan planDirectorySync(Path sourceDir, Path targetDir) throws IOException {
        return DirectoryTreeDiffSync.plan(sourceDir, targetDir);
    }

    public static SyncPlan planDirectorySync(Path sourceDir, Path targetDir, SyncOptions options) throws IOException {
        return DirectoryTreeDiffSync.plan(sourceDir, targetDir, options);
    }

    public static SyncApplyResult applyDirectorySync(SyncPlan plan) throws IOException {
        return DirectoryTreeDiffSync.apply(plan);
    }

    // -------------------------------------------------------------------------
    // 15. 3-Stage Duplicate File Finder
    // -------------------------------------------------------------------------

    public static DuplicateScanReport findDuplicateFiles(Path rootDirectory) throws IOException {
        return DuplicateFileFinder.scan(rootDirectory);
    }

    public static DuplicateScanReport findDuplicateFiles(Path rootDirectory, DuplicateFinderOptions options)
            throws IOException {
        return DuplicateFileFinder.scan(rootDirectory, options);
    }

    public static DuplicateScanReport findDuplicateFiles(List<Path> rootDirectories, DuplicateFinderOptions options)
            throws IOException {
        return DuplicateFileFinder.scan(rootDirectories, options);
    }

    // -------------------------------------------------------------------------
    // 16. Gitignore Path Filter (Batch 4)
    // -------------------------------------------------------------------------

    public static com.msp.sys.gitignore.GitignorePathFilter parseGitignore(String content) {
        return com.msp.sys.gitignore.GitignorePathFilter.parse(content);
    }

    // -------------------------------------------------------------------------
    // 17. Parallel File Glob Walker (Batch 4)
    // -------------------------------------------------------------------------

    public static List<Path> walkGlobParallel(Path rootDir, String globPattern) throws IOException {
        return com.msp.sys.globwalker.ParallelFileGlobWalker.walk(rootDir, globPattern);
    }

    // -------------------------------------------------------------------------
    // 18. Cross-OS Filename Sanitizer (Batch 4)
    // -------------------------------------------------------------------------

    public static String sanitizeFilename(String rawFilename) {
        return com.msp.sys.filenamesanitizer.CrossOsFilenameSanitizer.sanitize(rawFilename);
    }

    // -------------------------------------------------------------------------
    // 19. Disk Quota Watcher (Batch 4)
    // -------------------------------------------------------------------------

    public static com.msp.sys.diskquota.DiskQuotaWatcher.QuotaReport inspectDiskQuota(
            Path dir, long quotaBytes, double warningRatio, double criticalRatio) throws IOException {
        return new com.msp.sys.diskquota.DiskQuotaWatcher(quotaBytes, warningRatio, criticalRatio).inspect(dir);
    }

    // -------------------------------------------------------------------------
    // 20. Temp Workspace Reaper (Batch 4)
    // -------------------------------------------------------------------------

    public static com.msp.sys.tempreaper.TempWorkspaceReaper.ReapReport reapTempWorkspace(
            Path root, java.time.Duration maxAge, boolean dryRun) throws IOException {
        return new com.msp.sys.tempreaper.TempWorkspaceReaper().reap(root, maxAge, dryRun);
    }

    // -------------------------------------------------------------------------
    // 21. Zip Slip Safe Extractor (Batch 5)
    // -------------------------------------------------------------------------

    public static List<Path> extractZipSafely(
            java.io.InputStream zipStream, Path targetDir, int maxEntries, long maxTotalBytes) throws IOException {
        return com.msp.sys.zipslip.ZipSlipSafeExtractor.extract(
                zipStream, targetDir, new com.msp.sys.zipslip.ZipSlipSafeExtractor.Limits(maxEntries, maxTotalBytes));
    }

    // -------------------------------------------------------------------------
    // 22. JAR Manifest Reader (Batch 5)
    // -------------------------------------------------------------------------

    public static com.msp.sys.jarmanifest.JarManifestReader.ManifestInfo readManifestString(String manifestText)
            throws IOException {
        return com.msp.sys.jarmanifest.JarManifestReader.readFromString(manifestText);
    }

    // -------------------------------------------------------------------------
    // 23. Classpath Resource Scanner (Batch 5)
    // -------------------------------------------------------------------------

    public static List<String> scanDirectoryResources(Path rootDir, String suffix) throws IOException {
        return com.msp.sys.resourcelist.ClasspathResourceScanner.scanDirectory(rootDir, suffix);
    }

    // -------------------------------------------------------------------------
    // 24. Process CPU & Memory Sampler (Batch 5)
    // -------------------------------------------------------------------------

    public static com.msp.sys.procmetrics.ProcessCpuMemSampler.ResourceSnapshot sampleProcessResources() {
        return com.msp.sys.procmetrics.ProcessCpuMemSampler.sample();
    }

    // -------------------------------------------------------------------------
    // 25. JVM GC Pause Monitor (Batch 5)
    // -------------------------------------------------------------------------

    public static com.msp.sys.gcmonitor.JvmGcPauseMonitor newGcPauseMonitor() {
        return new com.msp.sys.gcmonitor.JvmGcPauseMonitor();
    }

    // -------------------------------------------------------------------------
    // 26. JVM Metaspace & Direct Memory Probe (Batch 6)
    // -------------------------------------------------------------------------

    public static com.msp.sys.offheap.JvmMetaspaceDirectMemProbe.OffHeapSnapshot sampleOffHeapMemory() {
        return com.msp.sys.offheap.JvmMetaspaceDirectMemProbe.sample();
    }

    // -------------------------------------------------------------------------
    // 27. JVM Flag Args Inspector (Batch 6)
    // -------------------------------------------------------------------------

    public static com.msp.sys.jvmflags.JvmFlagArgsInspector.ParsedJvmArgs parseJvmArgs(List<String> args) {
        return com.msp.sys.jvmflags.JvmFlagArgsInspector.parse(args);
    }

    // -------------------------------------------------------------------------
    // 28. OS Distro & Arch Detector (Batch 6)
    // -------------------------------------------------------------------------

    public static com.msp.sys.osdetect.OsDistroArchDetector.PlatformInfo detectHostPlatform() {
        return com.msp.sys.osdetect.OsDistroArchDetector.detectCurrent();
    }

    // -------------------------------------------------------------------------
    // 29. Shell Command Escaper (Batch 6)
    // -------------------------------------------------------------------------

    public static String escapeShellArg(String arg, com.msp.sys.shellescape.ShellCommandEscaper.ShellDialect dialect) {
        return com.msp.sys.shellescape.ShellCommandEscaper.escapeArg(arg, dialect);
    }

    // -------------------------------------------------------------------------
    // 30. Process Supervisor Restart Policy (Batch 6)
    // -------------------------------------------------------------------------

    public static com.msp.sys.procsup.ProcessSupervisorRestartPolicy newProcessSupervisorPolicy(
            int maxRestarts, java.time.Duration window, java.time.Duration initialBackoff,
            java.time.Duration maxBackoff, java.time.Clock clock) {
        return new com.msp.sys.procsup.ProcessSupervisorRestartPolicy(maxRestarts, window, initialBackoff, maxBackoff, clock);
    }

    // -------------------------------------------------------------------------
    // 31. Process Output Ring Capture (Batch 7)
    // -------------------------------------------------------------------------

    public static com.msp.sys.ringcapture.ProcessOutputRingCapture newOutputRingCapture(int capacityBytes) {
        return new com.msp.sys.ringcapture.ProcessOutputRingCapture(capacityBytes);
    }

    // -------------------------------------------------------------------------
    // 32. Stdin TTY Prompt Helper (Batch 7)
    // -------------------------------------------------------------------------

    public static com.msp.sys.ttyprompt.StdinTtyPromptHelper newTtyPrompt(
            java.io.BufferedReader in, java.io.PrintWriter out) {
        return new com.msp.sys.ttyprompt.StdinTtyPromptHelper(in, out);
    }

    // -------------------------------------------------------------------------
    // 33. CLI Progress Bar Renderer (Batch 7)
    // -------------------------------------------------------------------------

    public static String renderCliProgressBar(long current, long total, int barWidth, java.time.Duration elapsed) {
        return com.msp.sys.progressbar.CliProgressBarRenderer.renderBar(current, total, barWidth, elapsed);
    }

    // -------------------------------------------------------------------------
    // 34. CLI Tree Visualizer (Batch 7)
    // -------------------------------------------------------------------------

    public static String renderCliTree(
            com.msp.sys.clitree.CliTreeVisualizer.TreeNode root,
            com.msp.sys.clitree.CliTreeVisualizer.Style style) {
        return com.msp.sys.clitree.CliTreeVisualizer.render(root, style);
    }

    // -------------------------------------------------------------------------
    // 35. CLI Side-by-Side Diff Viewer (Batch 7)
    // -------------------------------------------------------------------------

    public static String renderSideBySideDiff(String left, String right, int columnWidth, boolean ansiColor) {
        return com.msp.sys.sidediff.CliSideBySideDiffViewer.render(left, right, columnWidth, ansiColor);
    }

    // -------------------------------------------------------------------------
    // 36–40. Batch 8 Expansion
    // -------------------------------------------------------------------------

    public static byte[] stripEncodingBom(byte[] data) {
        return com.msp.sys.bomconv.FileEncodingBomConverter.stripBom(data);
    }

    public static String normalizeLineEndings(String text, com.msp.sys.eolnorm.LineEndingNormalizer.LineEnding target) {
        return com.msp.sys.eolnorm.LineEndingNormalizer.normalize(text, target);
    }

    public static com.msp.sys.binpatch.BinaryDeltaPatchEngine.BinaryPatch diffBinaryPatch(byte[] source, byte[] target) {
        return com.msp.sys.binpatch.BinaryDeltaPatchEngine.diff(source, target);
    }

    public static String generateSha256Manifest(Path baseDir, List<String> relativePaths) throws IOException {
        return com.msp.sys.sha256sum.ChecksumManifestSha256Sum.generateManifest(baseDir, relativePaths);
    }

    public static com.msp.sys.sparsezero.SparseZeroChunkScanner.SparseImage scanSparseZeros(byte[] raw, int minHoleBytes) {
        return com.msp.sys.sparsezero.SparseZeroChunkScanner.scan(raw, minHoleBytes);
    }

    // -------------------------------------------------------------------------
    // 41–45. Batch 9 Expansion
    // -------------------------------------------------------------------------

    public static com.msp.sys.fdprobe.FileDescriptorLimitProbe.ProbeSnapshot probeFileDescriptorLimit(
            double warningRatio, double criticalRatio) {
        return com.msp.sys.fdprobe.FileDescriptorLimitProbe.probe(warningRatio, criticalRatio);
    }

    public static List<com.msp.sys.nicinv.NetworkInterfaceInventory.NicInfo> collectNetworkInterfaces()
            throws java.net.SocketException {
        return com.msp.sys.nicinv.NetworkInterfaceInventory.collectAll();
    }

    public static com.msp.sys.shutdownorder.OrderedShutdownHookRunner newOrderedShutdownRunner() {
        return new com.msp.sys.shutdownorder.OrderedShutdownHookRunner();
    }

    public static com.msp.sys.reloadtrig.FileChangeReloadTrigger newFileReloadTrigger(Path filePath) {
        return new com.msp.sys.reloadtrig.FileChangeReloadTrigger(filePath);
    }

    public static com.msp.sys.heartbeatfile.DaemonHeartbeatFileToucher newHeartbeatFileToucher(
            Path heartbeatFile, java.time.Clock clock) {
        return new com.msp.sys.heartbeatfile.DaemonHeartbeatFileToucher(heartbeatFile, clock);
    }

    // -------------------------------------------------------------------------
    // 46–50. Batch 10 Expansion
    // -------------------------------------------------------------------------

    public static long teeCopyStream(java.io.InputStream in, java.io.OutputStream... sinks) throws IOException {
        return com.msp.sys.teestream.PipeTeeMultiplexStream.teeCopy(in, sinks);
    }

    public static com.msp.sys.digeststream.CountingDigestStream.DigestSummary digestStream(
            java.io.InputStream in, String algorithm) throws IOException {
        return com.msp.sys.digeststream.CountingDigestStream.digestOnly(in, algorithm);
    }

    public static com.msp.sys.chunkupload.ChunkedFileUploadAssembler newChunkedUploadAssembler(
            Path stagingDir, int totalChunks) throws IOException {
        return new com.msp.sys.chunkupload.ChunkedFileUploadAssembler(stagingDir, totalChunks);
    }

    public static byte[] writeUstarArchive(List<com.msp.sys.tarwriter.UstarTarArchiveWriter.TarEntry> entries)
            throws IOException {
        return com.msp.sys.tarwriter.UstarTarArchiveWriter.writeArchive(entries);
    }

    public static com.msp.sys.envsecret.EnvSecretFileResolver newEnvSecretResolver(Map<String, String> env) {
        return new com.msp.sys.envsecret.EnvSecretFileResolver(env);
    }
}
