package com.msp.sys.sstable;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.SortedMap;
import java.util.TreeMap;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SstableTest {

    @Test
    void flushAndBinarySearchGetAcrossMultipleSparseBlocks(@TempDir Path tempDir) throws IOException {
        Path sstFile = tempDir.resolve("lsm/level0-001.sst");
        SortedMap<String, byte[]> memtable = new TreeMap<>();
        for (int i = 0; i < 100; i++) {
            String key = String.format("key-%03d", i);
            memtable.put(key, ("value-" + i).getBytes(StandardCharsets.UTF_8));
        }

        SstableMetadata meta = SstableWriter.flush(memtable, sstFile, 8);
        assertEquals(100L, meta.entryCount());
        assertEquals(13, meta.sparseIndexEntries()); // ceil(100 / 8) = 13

        try (SstableReader reader = SstableReader.open(sstFile)) {
            assertEquals(100L, reader.metadata().entryCount());
            for (int i = 0; i < 100; i++) {
                String key = String.format("key-%03d", i);
                assertEquals(Optional.of("value-" + i), reader.lookup(key).valueAsUtf8());
            }
            assertTrue(reader.get("key-").isEmpty());
            assertTrue(reader.get("key-050a").isEmpty());
            assertTrue(reader.get("zzz").isEmpty());
        }
    }

    @Test
    void tombstoneDistinguishesDeletedKeyFromMissingKey(@TempDir Path tempDir) throws IOException {
        Path sstFile = tempDir.resolve("tombstones.sst");
        SortedMap<String, byte[]> memtable = new TreeMap<>();
        memtable.put("alpha", "alive".getBytes(StandardCharsets.UTF_8));
        memtable.put("beta", SstableWriter.TOMBSTONE);
        memtable.put("gamma", "still-here".getBytes(StandardCharsets.UTF_8));

        SstableWriter.flush(memtable, sstFile, 2);

        try (SstableReader reader = SstableReader.open(sstFile)) {
            SstableLookup alpha = reader.lookup("alpha");
            assertTrue(alpha.isFound());
            assertEquals(Optional.of("alive"), alpha.valueAsUtf8());

            SstableLookup beta = reader.lookup("beta");
            assertTrue(beta.isTombstone());
            assertTrue(reader.get("beta").isEmpty());

            SstableLookup missing = reader.lookup("delta");
            assertTrue(missing.isNotFound());
        }
    }

    @Test
    void rangeScanReturnsSortedLiveEntriesAndOptionallyTombstones(@TempDir Path tempDir) throws IOException {
        Path sstFile = tempDir.resolve("range.sst");
        SortedMap<String, byte[]> memtable = new TreeMap<>();
        memtable.put("user:001", "Alice".getBytes(StandardCharsets.UTF_8));
        memtable.put("user:002", SstableWriter.TOMBSTONE);
        memtable.put("user:003", "Charlie".getBytes(StandardCharsets.UTF_8));
        memtable.put("user:004", "Dana".getBytes(StandardCharsets.UTF_8));
        memtable.put("user:005", "Eve".getBytes(StandardCharsets.UTF_8));

        SstableWriter.flush(memtable, sstFile, 2);

        try (SstableReader reader = SstableReader.open(sstFile)) {
            List<SstableEntry> liveRange = reader.rangeScan("user:001", "user:005");
            assertEquals(3, liveRange.size());
            assertEquals("user:001", liveRange.get(0).key());
            assertEquals("user:003", liveRange.get(1).key());
            assertEquals("user:004", liveRange.get(2).key());

            List<SstableEntry> withTombstones = reader.rangeScan("user:001", "user:005", true);
            assertEquals(4, withTombstones.size());
            assertTrue(withTombstones.get(1).tombstone());
            assertEquals("user:002", withTombstones.get(1).key());

            // Unbounded scan
            assertEquals(4, reader.rangeScan(null, null).size());
        }
    }

    @Test
    void emptyMemtableFlushAndReadWorksCleanly(@TempDir Path tempDir) throws IOException {
        Path sstFile = tempDir.resolve("empty.sst");
        SstableMetadata meta = SstableWriter.flush(new TreeMap<>(), sstFile);
        assertEquals(0L, meta.entryCount());
        assertEquals(0, meta.sparseIndexEntries());

        try (SstableReader reader = SstableReader.open(sstFile)) {
            assertTrue(reader.lookup("anything").isNotFound());
            assertTrue(reader.rangeScan(null, null).isEmpty());
        }
    }

    @Test
    void unicodeKeysAndEmptyByteArrayValuesPreserved(@TempDir Path tempDir) throws IOException {
        Path sstFile = tempDir.resolve("unicode.sst");
        SortedMap<String, byte[]> memtable = new TreeMap<>();
        memtable.put("키-가", new byte[0]);
        memtable.put("키-나", "값-테스트".getBytes(StandardCharsets.UTF_8));

        SstableWriter.flush(memtable, sstFile, 1);

        try (SstableReader reader = SstableReader.open(sstFile)) {
            assertArrayEquals(new byte[0], reader.get("키-가").orElseThrow());
            assertEquals(Optional.of("값-테스트"), reader.lookup("키-나").valueAsUtf8());
        }
    }

    @Test
    void corruptedFileAndInvalidArgumentsThrowExceptions(@TempDir Path tempDir) throws IOException {
        Path corrupt = tempDir.resolve("corrupt.sst");
        Files.write(corrupt, "not-an-sstable-file-with-invalid-footer-bytes!".getBytes(StandardCharsets.UTF_8));

        assertThrows(IOException.class, () -> SstableReader.open(corrupt));
        assertThrows(IllegalArgumentException.class,
                () -> SstableWriter.flush(new TreeMap<>(), tempDir.resolve("bad.sst"), 0));
    }
}
