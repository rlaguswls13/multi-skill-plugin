package com.msp.sys.reversereader;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ReverseLineFileReaderTest {

    @Test
    void readsLinesInReverseOrderWithLfAndCrlf(@TempDir Path tempDir) throws IOException {
        Path lfFile = tempDir.resolve("lf.log");
        Files.writeString(lfFile, "alpha\nbeta\ngamma\n", StandardCharsets.UTF_8);

        try (ReverseLineFileReader reader = ReverseLineFileReader.open(lfFile)) {
            assertEquals("gamma", reader.readLine());
            assertEquals("beta", reader.readLine());
            assertEquals("alpha", reader.readLine());
            assertNull(reader.readLine());
        }

        Path crlfFile = tempDir.resolve("crlf.log");
        Files.writeString(crlfFile, "first\r\nsecond\r\nthird", StandardCharsets.UTF_8);

        try (ReverseLineFileReader reader = ReverseLineFileReader.open(crlfFile)) {
            List<String> lines = new ArrayList<>();
            reader.forEach(lines::add);
            assertEquals(List.of("third", "second", "first"), lines);
        }
    }

    @Test
    void handlesTinyChunkSizeSplittingMultibyteUtf8AndCrlf(@TempDir Path tempDir) throws IOException {
        Path file = tempDir.resolve("utf8.log");
        String content = "안녕하세요-1\r\n로그스트리밍-2\r\n🚀이모지-3\n";
        Files.writeString(file, content, StandardCharsets.UTF_8);

        // Chunk size of 3 bytes intentionally splits 3-byte Korean chars, 4-byte emoji, and \r\n
        try (ReverseLineFileReader reader = ReverseLineFileReader.open(file, 3)) {
            assertEquals(List.of("🚀이모지-3", "로그스트리밍-2", "안녕하세요-1"), reader.readLastLines(10));
        }
    }

    @Test
    void handlesEmptyFileAndBlankLinesConsistentlyWithReadAllLines(@TempDir Path tempDir) throws IOException {
        String[] cases = {"", "\n", "\r\n", "a\n\n", "\n\n", "a\r\n\r\n"};
        for (int i = 0; i < cases.length; i++) {
            Path f = tempDir.resolve("case-" + i + ".txt");
            Files.writeString(f, cases[i], StandardCharsets.UTF_8);

            List<String> expected = new ArrayList<>(Files.readAllLines(f, StandardCharsets.UTF_8));
            Collections.reverse(expected);

            try (ReverseLineFileReader reader = ReverseLineFileReader.open(f, 2)) {
                List<String> actual = new ArrayList<>();
                String line;
                while ((line = reader.readLine()) != null) {
                    actual.add(line);
                }
                assertEquals(expected, actual, "Mismatch for case index " + i);
            }
        }
    }

    @Test
    void tailReturnsLastNLinesInChronologicalOrder(@TempDir Path tempDir) throws IOException {
        Path file = tempDir.resolve("tail.log");
        StringBuilder sb = new StringBuilder();
        for (int i = 1; i <= 20; i++) {
            sb.append("line-").append(i).append('\n');
        }
        Files.writeString(file, sb.toString(), StandardCharsets.UTF_8);

        assertEquals(List.of(), ReverseLineFileReader.tail(file, 0));
        assertEquals(List.of("line-18", "line-19", "line-20"), ReverseLineFileReader.tail(file, 3));
        assertEquals(20, ReverseLineFileReader.tail(file, 100).size());
    }

    @Test
    void streamAndIteratorWorkAcrossLargeFile(@TempDir Path tempDir) throws IOException {
        Path file = tempDir.resolve("large.log");
        StringBuilder sb = new StringBuilder();
        int total = 2000;
        for (int i = 0; i < total; i++) {
            sb.append("entry-").append(String.format("%05d", i)).append('\n');
        }
        Files.writeString(file, sb.toString(), StandardCharsets.UTF_8);

        try (ReverseLineFileReader reader = ReverseLineFileReader.open(file, 128);
             var stream = reader.stream()) {
            List<String> top5 = stream.limit(5).toList();
            assertEquals(List.of("entry-01999", "entry-01998", "entry-01997", "entry-01996", "entry-01995"), top5);
        }
    }

    @Test
    void rejectsInvalidArgumentsAndClosedReader(@TempDir Path tempDir) throws IOException {
        Path file = tempDir.resolve("check.log");
        Files.writeString(file, "hello\n", StandardCharsets.UTF_8);

        assertThrows(IllegalArgumentException.class, () -> ReverseLineFileReader.open(file, 0));
        assertThrows(IllegalArgumentException.class, () -> ReverseLineFileReader.tail(file, -1));

        ReverseLineFileReader reader = ReverseLineFileReader.open(file);
        reader.close();
        assertTrue(reader.isClosed());
        assertThrows(IOException.class, reader::readLine);
    }
}
