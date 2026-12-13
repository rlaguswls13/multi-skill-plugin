package com.msp.sys.extsort;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Random;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ExternalMergeSorterTest {

    @Test
    void sortsLargeUnsortedFileAcrossMultipleRunsAndCleansUpTempFiles(@TempDir Path tempDir) throws IOException {
        Path input = tempDir.resolve("unsorted.txt");
        Path output = tempDir.resolve("sorted.txt");
        Path runTempDir = tempDir.resolve("runs");

        List<String> lines = new ArrayList<>();
        for (int i = 0; i < 500; i++) {
            lines.add(String.format("record-%04d", i));
        }
        Collections.shuffle(lines, new Random(42));
        Files.write(input, lines, StandardCharsets.UTF_8);

        ExternalSortConfig config = ExternalSortConfig.builder()
                .maxLinesPerChunk(25)
                .tempDirectory(runTempDir)
                .build();

        ExternalSortResult result = ExternalMergeSorter.sort(input, output, config);

        assertEquals(500L, result.totalInputLines());
        assertEquals(500L, result.totalOutputLines());
        assertEquals(20, result.runCount());

        List<String> expected = new ArrayList<>(lines);
        Collections.sort(expected);
        assertEquals(expected, Files.readAllLines(output, StandardCharsets.UTF_8));

        try (Stream<Path> remaining = Files.list(runTempDir)) {
            assertEquals(0L, remaining.count(), "All temporary run files must be deleted");
        }
    }

    @Test
    void supportsCustomReverseAndNumericComparators(@TempDir Path tempDir) throws IOException {
        Path input = tempDir.resolve("numbers.txt");
        Path output = tempDir.resolve("numbers-sorted.txt");
        Files.write(input, List.of("100", "2", "35", "9", "1000", "4"), StandardCharsets.UTF_8);

        ExternalSortConfig config = ExternalSortConfig.builder()
                .maxLinesPerChunk(2)
                .comparator(Comparator.<String>comparingInt(Integer::parseInt).reversed())
                .build();

        ExternalSortResult result = ExternalMergeSorter.sort(input, output, config);

        assertEquals(3, result.runCount());
        assertEquals(List.of("1000", "100", "35", "9", "4", "2"), Files.readAllLines(output, StandardCharsets.UTF_8));
    }

    @Test
    void deduplicatesLinesAcrossRunBoundaries(@TempDir Path tempDir) throws IOException {
        Path input = tempDir.resolve("dups.txt");
        Path output = tempDir.resolve("unique.txt");
        Files.write(input, List.of("banana", "apple", "cherry", "apple", "banana", "date", "cherry"),
                StandardCharsets.UTF_8);

        ExternalSortConfig config = ExternalSortConfig.builder()
                .maxLinesPerChunk(2)
                .deduplicate(true)
                .build();

        ExternalSortResult result = ExternalMergeSorter.sort(input, output, config);

        assertEquals(7L, result.totalInputLines());
        assertEquals(4L, result.totalOutputLines());
        assertEquals(List.of("apple", "banana", "cherry", "date"), Files.readAllLines(output, StandardCharsets.UTF_8));
    }

    @Test
    void handlesEmptyAndSingleLineFiles(@TempDir Path tempDir) throws IOException {
        Path emptyIn = tempDir.resolve("empty.txt");
        Path emptyOut = tempDir.resolve("empty-out.txt");
        Files.writeString(emptyIn, "", StandardCharsets.UTF_8);

        ExternalSortResult emptyResult = ExternalMergeSorter.sort(emptyIn, emptyOut);
        assertEquals(0L, emptyResult.totalInputLines());
        assertEquals(0L, emptyResult.totalOutputLines());
        assertEquals(0, emptyResult.runCount());
        assertTrue(Files.readAllLines(emptyOut, StandardCharsets.UTF_8).isEmpty());

        Path singleIn = tempDir.resolve("single.txt");
        Path singleOut = tempDir.resolve("single-out.txt");
        Files.writeString(singleIn, "only-one\n", StandardCharsets.UTF_8);

        ExternalSortResult singleResult = ExternalMergeSorter.sort(singleIn, singleOut);
        assertEquals(1L, singleResult.totalOutputLines());
        assertEquals(1, singleResult.runCount());
        assertEquals(List.of("only-one"), Files.readAllLines(singleOut, StandardCharsets.UTF_8));
    }

    @Test
    void cleansUpTempRunsEvenWhenComparatorThrows(@TempDir Path tempDir) throws IOException {
        Path input = tempDir.resolve("bad.txt");
        Path output = tempDir.resolve("bad-out.txt");
        Path runDir = tempDir.resolve("bad-runs");
        Files.write(input, List.of("10", "20", "not-a-number", "30"), StandardCharsets.UTF_8);

        ExternalSortConfig config = ExternalSortConfig.builder()
                .maxLinesPerChunk(2)
                .tempDirectory(runDir)
                .comparator(Comparator.comparingInt(Integer::parseInt))
                .build();

        assertThrows(NumberFormatException.class, () -> ExternalMergeSorter.sort(input, output, config));

        try (Stream<Path> remaining = Files.list(runDir)) {
            assertEquals(0L, remaining.count(), "Temp runs must be cleaned up on failure");
        }
    }

    @Test
    void splitsByByteBudgetAndPreservesUtf8(@TempDir Path tempDir) throws IOException {
        Path input = tempDir.resolve("korean.txt");
        Path output = tempDir.resolve("korean-sorted.txt");
        List<String> words = List.of("하늘", "가을", "바다", "나무", "다람쥐", "구름");
        Files.write(input, words, StandardCharsets.UTF_8);

        ExternalSortConfig config = ExternalSortConfig.builder()
                .maxChunkBytes(96L)
                .build();

        ExternalSortResult result = ExternalMergeSorter.sort(input, output, config);

        assertTrue(result.runCount() >= 2, "Expected multiple runs due to small byte budget");
        List<String> expected = new ArrayList<>(words);
        Collections.sort(expected);
        assertEquals(expected, Files.readAllLines(output, StandardCharsets.UTF_8));
    }
}
