package com.msp.sys.chunkupload;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ChunkedFileUploadAssemblerTest {

    @Test
    void assemblesOutOfOrderChunksInExactOrder(@TempDir Path dir) throws IOException {
        var assembler = new ChunkedFileUploadAssembler(dir.resolve("stage"), 3);
        assembler.acceptChunk(2, "C".getBytes(StandardCharsets.UTF_8));
        assembler.acceptChunk(0, "A".getBytes(StandardCharsets.UTF_8));
        assertEquals(List.of(1), assembler.missingChunks());
        assembler.acceptChunk(1, "B".getBytes(StandardCharsets.UTF_8));

        Path out = dir.resolve("final.txt");
        var res = assembler.assemble(out, null);
        assertEquals(3L, res.totalBytes());
        assertEquals("ABC", Files.readString(out));
    }

    @Test
    void rejectsChecksumMismatchAndCleansOutput(@TempDir Path dir) throws IOException {
        var assembler = new ChunkedFileUploadAssembler(dir.resolve("stage"), 1);
        assembler.acceptChunk(0, "abc".getBytes(StandardCharsets.UTF_8));
        Path out = dir.resolve("bad.txt");
        assertThrows(IOException.class, () -> assembler.assemble(out, "0000"));
        assertFalse(Files.exists(out));
    }

    @Test
    void rejectsIncompleteAssembly(@TempDir Path dir) throws IOException {
        var assembler = new ChunkedFileUploadAssembler(dir.resolve("stage"), 2);
        assembler.acceptChunk(0, new byte[]{1});
        assertThrows(IllegalStateException.class, () -> assembler.assemble(dir.resolve("x"), null));
    }
}
