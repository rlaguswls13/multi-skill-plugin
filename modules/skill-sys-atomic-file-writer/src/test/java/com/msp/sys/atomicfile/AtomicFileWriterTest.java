package com.msp.sys.atomicfile;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AtomicFileWriterTest {

    @Test
    void writeNewFileAndVerifyNoLeftoverTempFiles(@TempDir Path tempDir) throws IOException {
        Path target = tempDir.resolve("config.json");
        byte[] payload = "{\"version\":1}".getBytes(StandardCharsets.UTF_8);

        AtomicWriteResult result = AtomicFileWriter.writeBytes(target, payload);

        assertEquals(target.toAbsolutePath().normalize(), result.target());
        assertEquals(payload.length, result.bytesWritten());
        assertArrayEquals(payload, Files.readAllBytes(target));

        try (Stream<Path> listing = Files.list(tempDir)) {
            List<String> files = listing.map(p -> p.getFileName().toString()).sorted().toList();
            assertEquals(List.of("config.json"), files);
        }
    }

    @Test
    void overwriteExistingFileAtomically(@TempDir Path tempDir) throws IOException {
        Path target = tempDir.resolve("state.dat");
        AtomicFileWriter.writeString(target, "initial-state-v1");
        AtomicFileWriter.writeString(target, "updated-state-v2");

        assertEquals("updated-state-v2", Files.readString(target, StandardCharsets.UTF_8));
    }

    @Test
    void autoCreatesMissingParentDirectories(@TempDir Path tempDir) throws IOException {
        Path target = tempDir.resolve("nested/sub/dir/app.conf");

        AtomicWriteResult result = AtomicFileWriter.writeString(target, "port=8080\n");

        assertTrue(Files.exists(target));
        assertEquals(10, result.bytesWritten());
        assertEquals("port=8080\n", Files.readString(target, StandardCharsets.UTF_8));
    }

    @Test
    void streamWriteWritesExactBytesAndSupportsUtf8(@TempDir Path tempDir) throws IOException {
        Path target = tempDir.resolve("report.txt");
        String expected = "안녕하세요 atomic-file-writer!\nLine 2";

        AtomicWriteResult result = AtomicFileWriter.writeStream(target, out -> {
            out.write(expected.getBytes(StandardCharsets.UTF_8));
        });

        assertEquals(expected.getBytes(StandardCharsets.UTF_8).length, result.bytesWritten());
        assertEquals(expected, Files.readString(target, StandardCharsets.UTF_8));
    }

    @Test
    void failedStreamWriteLeavesExistingTargetUntouchedAndCleansTempFile(@TempDir Path tempDir) throws IOException {
        Path target = tempDir.resolve("ledger.json");
        AtomicFileWriter.writeString(target, "committed-snapshot");

        IOException thrown = assertThrows(IOException.class, () ->
                AtomicFileWriter.writeStream(target, out -> {
                    out.write("partial-corrupted".getBytes(StandardCharsets.UTF_8));
                    throw new IOException("Simulated power loss");
                }));

        assertEquals("Simulated power loss", thrown.getMessage());
        assertEquals("committed-snapshot", Files.readString(target, StandardCharsets.UTF_8));

        try (Stream<Path> listing = Files.list(tempDir)) {
            List<String> files = listing.map(p -> p.getFileName().toString()).sorted().toList();
            assertEquals(List.of("ledger.json"), files);
        }
    }

    @Test
    void failWhenParentMissingAndCreateParentDirsFalse(@TempDir Path tempDir) {
        Path target = tempDir.resolve("missing/file.txt");
        AtomicWriteOptions noCreate = new AtomicWriteOptions(false, false, false, ".tmp-", ".atomic");

        assertThrows(IOException.class, () -> AtomicFileWriter.writeString(target, "x", StandardCharsets.UTF_8, noCreate));
    }

    @Test
    void rejectInvalidArguments(@TempDir Path tempDir) {
        Path target = tempDir.resolve("a.txt");
        assertThrows(NullPointerException.class, () -> AtomicFileWriter.writeBytes(null, new byte[0]));
        assertThrows(NullPointerException.class, () -> AtomicFileWriter.writeBytes(target, null));
        assertThrows(IllegalArgumentException.class, () -> new AtomicWriteOptions(true, true, true, "ab", ".tmp"));
    }
}
