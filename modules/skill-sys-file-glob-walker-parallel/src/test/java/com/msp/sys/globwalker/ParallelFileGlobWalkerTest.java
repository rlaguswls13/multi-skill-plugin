package com.msp.sys.globwalker;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ParallelFileGlobWalkerTest {

    @Test
    void matchesNestedJavaFilesDeterministically(@TempDir Path tempDir) throws Exception {
        Files.createDirectories(tempDir.resolve("a/sub"));
        Files.createDirectories(tempDir.resolve("b"));
        Files.writeString(tempDir.resolve("Root.java"), "class Root {}");
        Files.writeString(tempDir.resolve("a/sub/One.java"), "class One {}");
        Files.writeString(tempDir.resolve("b/Two.java"), "class Two {}");
        Files.writeString(tempDir.resolve("b/readme.md"), "hi");

        List<String> found = ParallelFileGlobWalker.walk(tempDir, "**.java").stream()
                .map(p -> tempDir.relativize(p).toString().replace('\\', '/'))
                .toList();
        assertEquals(List.of("Root.java", "a/sub/One.java", "b/Two.java"), found);
    }

    @Test
    void matchesTopLevelFilesOnlyWithSingleStar(@TempDir Path tempDir) throws Exception {
        Files.createDirectories(tempDir.resolve("sub"));
        Files.writeString(tempDir.resolve("top.txt"), "1");
        Files.writeString(tempDir.resolve("sub/nested.txt"), "2");

        List<String> found = ParallelFileGlobWalker.walk(tempDir, "*.txt").stream()
                .map(p -> tempDir.relativize(p).toString().replace('\\', '/'))
                .toList();
        assertEquals(List.of("top.txt"), found);
    }

    @Test
    void returnsEmptyListForEmptyDirectory(@TempDir Path tempDir) throws Exception {
        assertTrue(ParallelFileGlobWalker.walk(tempDir, "**").isEmpty());
    }

    @Test
    void acceptsExplicitGlobPrefix(@TempDir Path tempDir) throws Exception {
        Files.writeString(tempDir.resolve("data.json"), "{}");
        assertEquals(1, ParallelFileGlobWalker.walk(tempDir, "glob:*.json").size());
    }

    @Test
    void rejectsNonDirectoryRoot(@TempDir Path tempDir) throws Exception {
        Path file = tempDir.resolve("single.txt");
        Files.writeString(file, "x");
        assertThrows(IllegalArgumentException.class, () -> ParallelFileGlobWalker.walk(file, "*"));
    }
}
