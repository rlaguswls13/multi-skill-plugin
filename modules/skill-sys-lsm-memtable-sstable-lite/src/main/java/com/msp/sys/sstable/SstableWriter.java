package com.msp.sys.sstable;

import java.io.BufferedOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.SortedMap;
import java.util.TreeMap;

/**
 * Flushes an in-memory sorted memtable ({@link SortedMap}) into an immutable on-disk SSTable
 * with a sparse index and fixed 28-byte footer.
 *
 * <p>A {@code null} map value represents a deletion tombstone ({@link #TOMBSTONE}).
 */
public final class SstableWriter {

    public static final byte[] TOMBSTONE = null;
    public static final int DEFAULT_SPARSE_INDEX_INTERVAL = 16;

    static final int MAGIC = 0x53535431; // "SST1"
    static final int VERSION = 1;
    static final int FOOTER_SIZE = 28;
    static final byte FLAG_LIVE = 0x00;
    static final byte FLAG_TOMBSTONE = 0x01;

    private SstableWriter() {
    }

    /**
     * Flushes the sorted memtable to {@code outputFile} using the default sparse index interval (16).
     */
    public static SstableMetadata flush(SortedMap<String, byte[]> memtable, Path outputFile) throws IOException {
        return flush(memtable, outputFile, DEFAULT_SPARSE_INDEX_INTERVAL);
    }

    /**
     * Flushes the sorted memtable to {@code outputFile} recording a sparse index entry every
     * {@code sparseIndexInterval} keys.
     */
    public static SstableMetadata flush(
            SortedMap<String, byte[]> memtable,
            Path outputFile,
            int sparseIndexInterval
    ) throws IOException {
        Objects.requireNonNull(memtable, "memtable must not be null");
        Objects.requireNonNull(outputFile, "outputFile must not be null");
        if (sparseIndexInterval < 1) {
            throw new IllegalArgumentException("sparseIndexInterval must be >= 1");
        }

        // Ensure canonical natural String ordering regardless of caller's comparator
        SortedMap<String, byte[]> canonical = memtable.comparator() == null
                ? memtable
                : new TreeMap<>(memtable);

        Path parent = outputFile.toAbsolutePath().normalize().getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }

        List<IndexRecord> sparseIndex = new ArrayList<>();
        long entryCount = 0L;
        long dataOffset = 0L;

        try (DataOutputStream out = new DataOutputStream(new BufferedOutputStream(
                Files.newOutputStream(
                        outputFile,
                        StandardOpenOption.CREATE,
                        StandardOpenOption.TRUNCATE_EXISTING,
                        StandardOpenOption.WRITE
                )))) {

            for (Map.Entry<String, byte[]> entry : canonical.entrySet()) {
                String key = Objects.requireNonNull(entry.getKey(), "SSTable key must not be null");
                byte[] keyBytes = key.getBytes(StandardCharsets.UTF_8);
                byte[] valBytes = entry.getValue();
                boolean isTombstone = (valBytes == null);

                if (entryCount % sparseIndexInterval == 0L) {
                    sparseIndex.add(new IndexRecord(keyBytes, dataOffset));
                }

                out.writeInt(keyBytes.length);
                out.write(keyBytes);
                out.writeByte(isTombstone ? FLAG_TOMBSTONE : FLAG_LIVE);
                if (isTombstone) {
                    out.writeInt(0);
                    dataOffset += 4L + keyBytes.length + 1L + 4L;
                } else {
                    out.writeInt(valBytes.length);
                    out.write(valBytes);
                    dataOffset += 4L + keyBytes.length + 1L + 4L + valBytes.length;
                }
                entryCount++;
            }

            long indexOffset = dataOffset;
            out.writeInt(sparseIndex.size());
            for (IndexRecord rec : sparseIndex) {
                out.writeInt(rec.keyBytes.length);
                out.write(rec.keyBytes);
                out.writeLong(rec.offset);
            }

            // Fixed 28-byte footer
            out.writeLong(indexOffset);
            out.writeLong(entryCount);
            out.writeInt(sparseIndexInterval);
            out.writeInt(VERSION);
            out.writeInt(MAGIC);
            out.flush();
        }

        long fileSize = Files.size(outputFile);
        return new SstableMetadata(outputFile, entryCount, sparseIndex.size(), sparseIndexInterval, fileSize);
    }

    private record IndexRecord(byte[] keyBytes, long offset) {
    }
}
