package com.msp.sys.extsort;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.PriorityQueue;

/**
 * K-Way external merge sorter for sorting text/line files larger than available heap memory.
 *
 * <p>Pipeline:
 * <ol>
 *   <li>Phase 1 (Split &amp; Sort): Reads input lines into memory-bounded chunks, sorts each chunk
 *       in memory, and flushes it to a temporary sorted run file.</li>
 *   <li>Phase 2 (K-Way Merge): Merges all sorted run files into the target output file using a
 *       {@link PriorityQueue} min-heap (with optional deduplication).</li>
 *   <li>Cleanup: Closes all run readers and deletes all temporary run files in a {@code finally} block,
 *       ensuring zero leftover files even when exceptions occur.</li>
 * </ol>
 */
public final class ExternalMergeSorter {

    private static final long PER_STRING_OVERHEAD_BYTES = 40L;

    private ExternalMergeSorter() {
    }

    public static ExternalSortResult sort(Path inputFile, Path outputFile) throws IOException {
        return sort(inputFile, outputFile, ExternalSortConfig.defaults());
    }

    public static ExternalSortResult sort(Path inputFile, Path outputFile, ExternalSortConfig config)
            throws IOException {
        Objects.requireNonNull(inputFile, "inputFile must not be null");
        Objects.requireNonNull(outputFile, "outputFile must not be null");
        Objects.requireNonNull(config, "config must not be null");

        if (!Files.isRegularFile(inputFile)) {
            throw new IOException("Input file does not exist or is not a regular file: " + inputFile);
        }

        Path parent = outputFile.toAbsolutePath().getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }

        Path tempDir = config.tempDirectory() != null ? config.tempDirectory() : parent;
        if (tempDir != null) {
            Files.createDirectories(tempDir);
        }

        List<Path> runFiles = new ArrayList<>();
        try {
            long totalInputLines = createSortedRuns(inputFile, tempDir, config, runFiles);
            long totalOutputLines = mergeRuns(runFiles, outputFile, config);
            return new ExternalSortResult(totalInputLines, totalOutputLines, runFiles.size(), outputFile);
        } finally {
            for (Path run : runFiles) {
                try {
                    Files.deleteIfExists(run);
                } catch (IOException ignored) {
                    // Best-effort cleanup of temp run files
                }
            }
        }
    }

    private static long createSortedRuns(
            Path inputFile,
            Path tempDir,
            ExternalSortConfig config,
            List<Path> runFiles
    ) throws IOException {
        long totalLines = 0L;
        List<String> chunk = new ArrayList<>();
        long currentChunkBytes = 0L;

        try (BufferedReader reader = Files.newBufferedReader(inputFile, config.charset())) {
            String line;
            while ((line = reader.readLine()) != null) {
                totalLines++;
                chunk.add(line);
                currentChunkBytes += estimateLineBytes(line);

                if (chunk.size() >= config.maxLinesPerChunk() || currentChunkBytes >= config.maxChunkBytes()) {
                    flushRun(chunk, tempDir, config, runFiles);
                    chunk.clear();
                    currentChunkBytes = 0L;
                }
            }
        }

        if (!chunk.isEmpty()) {
            flushRun(chunk, tempDir, config, runFiles);
            chunk.clear();
        }
        return totalLines;
    }

    private static void flushRun(
            List<String> chunk,
            Path tempDir,
            ExternalSortConfig config,
            List<Path> runFiles
    ) throws IOException {
        chunk.sort(config.comparator());
        Path runFile = tempDir != null
                ? Files.createTempFile(tempDir, "extsort-run-", ".tmp")
                : Files.createTempFile("extsort-run-", ".tmp");
        runFiles.add(runFile);

        try (BufferedWriter writer = Files.newBufferedWriter(runFile, config.charset())) {
            String prev = null;
            for (String line : chunk) {
                if (config.deduplicate() && prev != null && config.comparator().compare(prev, line) == 0) {
                    continue;
                }
                writer.write(line);
                writer.write('\n');
                prev = line;
            }
        }
    }

    private static long mergeRuns(
            List<Path> runFiles,
            Path outputFile,
            ExternalSortConfig config
    ) throws IOException {
        if (runFiles.isEmpty()) {
            try (BufferedWriter ignored = Files.newBufferedWriter(outputFile, config.charset())) {
                return 0L;
            }
        }

        List<BufferedReader> readers = new ArrayList<>(runFiles.size());
        Comparator<RunHead> headComparator = (a, b) -> {
            int cmp = config.comparator().compare(a.line(), b.line());
            return cmp != 0 ? cmp : Integer.compare(a.runIndex(), b.runIndex());
        };
        PriorityQueue<RunHead> heap = new PriorityQueue<>(runFiles.size(), headComparator);

        try {
            for (int i = 0; i < runFiles.size(); i++) {
                BufferedReader reader = Files.newBufferedReader(runFiles.get(i), config.charset());
                readers.add(reader);
                String first = reader.readLine();
                if (first != null) {
                    heap.offer(new RunHead(first, i));
                }
            }

            long written = 0L;
            String lastWritten = null;
            try (BufferedWriter writer = Files.newBufferedWriter(outputFile, config.charset())) {
                while (!heap.isEmpty()) {
                    RunHead smallest = heap.poll();
                    boolean isDuplicate = config.deduplicate()
                            && lastWritten != null
                            && config.comparator().compare(lastWritten, smallest.line()) == 0;

                    if (!isDuplicate) {
                        writer.write(smallest.line());
                        writer.write(config.lineSeparator());
                        lastWritten = smallest.line();
                        written++;
                    }

                    String next = readers.get(smallest.runIndex()).readLine();
                    if (next != null) {
                        heap.offer(new RunHead(next, smallest.runIndex()));
                    }
                }
            }
            return written;
        } finally {
            IOException firstError = null;
            for (BufferedReader reader : readers) {
                try {
                    reader.close();
                } catch (IOException e) {
                    if (firstError == null) {
                        firstError = e;
                    }
                }
            }
            if (firstError != null) {
                throw firstError;
            }
        }
    }

    private static long estimateLineBytes(String line) {
        return PER_STRING_OVERHEAD_BYTES + ((long) line.length() * 2L);
    }

    private record RunHead(String line, int runIndex) {
    }
}
