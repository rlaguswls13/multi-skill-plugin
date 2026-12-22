package com.msp.test.filetree;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class TempFileTreeBuilderTest {

    @Test
    void createsNestedFilesAndCleansUpOnClose() throws Exception {
        Path root;
        try (var tree = new TempFileTreeBuilder()
                .dir("empty-dir")
                .file("src/App.java", "class App {}")
                .binaryFile("bin/data.bin", new byte[]{1, 2, 3})
                .build("test-tree-")) {
            root = tree.root();
            assertTrue(Files.isDirectory(tree.resolve("empty-dir")));
            assertEquals("class App {}", Files.readString(tree.resolve("src/App.java")));
            assertArrayEquals(new byte[]{1, 2, 3}, Files.readAllBytes(tree.resolve("bin/data.bin")));
        }
        assertFalse(Files.exists(root));
    }

    @Test
    void rejectsPathTraversalOrAbsolutePaths() {
        var b = new TempFileTreeBuilder();
        assertThrows(IllegalArgumentException.class, () -> b.file("../escape.txt", "x"));
        assertThrows(IllegalArgumentException.class, () -> b.dir("/etc"));
    }

    @Test
    void allowsBuildingEmptyTree() throws Exception {
        try (var tree = new TempFileTreeBuilder().build(null)) {
            assertTrue(Files.isDirectory(tree.root()));
        }
    }
}
