package com.msp.sys.dedup;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DuplicateFileFinderTest {

    @Test
    void findsExactDuplicatesAcrossNestedDirectoriesAndCalculatesReclaimableBytes(@TempDir Path tempDir)
            throws IOException {
        write(tempDir.resolve("a/report.txt"), "duplicate-payload-12345");
        write(tempDir.resolve("b/copy1.txt"), "duplicate-payload-12345");
        write(tempDir.resolve("c/copy2.txt"), "duplicate-payload-12345");
        write(tempDir.resolve("unique.txt"), "only-once");

        DuplicateScanReport report = DuplicateFileFinder.scan(tempDir);

        assertEquals(4L, report.totalFilesScanned());
        assertTrue(report.hasDuplicates());
        assertEquals(1, report.duplicateGroups().size());
        assertEquals(2, report.totalDuplicateFiles());
        assertEquals(23L * 2L, report.totalReclaimableBytes());

        DuplicateGroup group = report.duplicateGroups().get(0);
        assertEquals(64, group.sha256().length());
        assertEquals(3, group.files().size());
    }

    @Test
    void prunesUniqueSizesAtStage1WithoutComputingFullHashes(@TempDir Path tempDir) throws IOException {
        write(tempDir.resolve("f1.bin"), "a");
        write(tempDir.resolve("f2.bin"), "bb");
        write(tempDir.resolve("f3.bin"), "ccc");

        DuplicateScanReport report = DuplicateFileFinder.scan(tempDir);

        assertFalse(report.hasDuplicates());
        assertEquals(0, report.sizeCandidateGroups());
        assertEquals(0, report.partialHashCandidateGroups());
        assertEquals(0, report.fullHashesComputed());
    }

    @Test
    void prunesSameSizeDifferentHeaderAtStage2WithoutComputingFullHashes(@TempDir Path tempDir) throws IOException {
        byte[] data1 = new byte[200];
        byte[] data2 = new byte[200];
        Arrays.fill(data1, (byte) 'X');
        Arrays.fill(data2, (byte) 'X');
        data2[0] = 'Y'; // differs in head sample

        Files.write(tempDir.resolve("same-size-1.bin"), data1);
        Files.write(tempDir.resolve("same-size-2.bin"), data2);

        DuplicateScanReport report = DuplicateFileFinder.scan(tempDir, DuplicateFinderOptions.of(32, 1));

        assertFalse(report.hasDuplicates());
        assertEquals(1, report.sizeCandidateGroups());
        assertEquals(0, report.partialHashCandidateGroups());
        assertEquals(0, report.fullHashesComputed());
    }

    @Test
    void rejectsSameSizeSameHeadAndTailWithDifferentMiddleAtStage3(@TempDir Path tempDir) throws IOException {
        byte[] data1 = new byte[256];
        byte[] data2 = new byte[256];
        Arrays.fill(data1, (byte) 'A');
        Arrays.fill(data2, (byte) 'A');
        data2[128] = 'Z'; // differs ONLY in the middle, outside 32B head and 32B tail

        Files.write(tempDir.resolve("mid-1.bin"), data1);
        Files.write(tempDir.resolve("mid-2.bin"), data2);

        DuplicateScanReport report = DuplicateFileFinder.scan(tempDir, DuplicateFinderOptions.of(32, 1));

        assertFalse(report.hasDuplicates());
        assertEquals(1, report.sizeCandidateGroups());
        assertEquals(1, report.partialHashCandidateGroups());
        assertEquals(2, report.fullHashesComputed());
    }

    @Test
    void respectsMinFileSizeBytesForEmptyFiles(@TempDir Path tempDir) throws IOException {
        write(tempDir.resolve("empty1.txt"), "");
        write(tempDir.resolve("empty2.txt"), "");

        // Default minFileSizeBytes = 1 skips empty files
        DuplicateScanReport defaultReport = DuplicateFileFinder.scan(tempDir);
        assertEquals(0L, defaultReport.totalFilesScanned());
        assertFalse(defaultReport.hasDuplicates());

        // minFileSizeBytes = 0 includes empty duplicate files
        DuplicateScanReport includeEmpty = DuplicateFileFinder.scan(tempDir, DuplicateFinderOptions.of(64, 0));
        assertEquals(2L, includeEmpty.totalFilesScanned());
        assertEquals(1, includeEmpty.duplicateGroups().size());
        assertEquals(0L, includeEmpty.totalReclaimableBytes());
    }

    @Test
    void scansMultipleRootDirectoriesAndRejectsInvalidInputs(@TempDir Path tempDir) throws IOException {
        Path root1 = tempDir.resolve("root1");
        Path root2 = tempDir.resolve("root2");
        write(root1.resolve("shared.dat"), "cross-root-duplicate");
        write(root2.resolve("nested/shared-copy.dat"), "cross-root-duplicate");

        DuplicateScanReport report = DuplicateFileFinder.scan(List.of(root1, root2), DuplicateFinderOptions.defaults());
        assertEquals(1, report.duplicateGroups().size());
        assertEquals(20L, report.totalReclaimableBytes());

        assertThrows(IllegalArgumentException.class, () -> DuplicateFinderOptions.of(0, 1));
        assertThrows(IllegalArgumentException.class, () -> DuplicateFinderOptions.of(64, -1));
        assertThrows(IOException.class, () -> DuplicateFileFinder.scan(tempDir.resolve("non-existent")));
    }

    private static void write(Path path, String content) throws IOException {
        Files.createDirectories(path.getParent());
        Files.writeString(path, content, StandardCharsets.UTF_8);
    }
}
