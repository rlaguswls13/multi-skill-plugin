package com.msp.sys.resourcelist;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ClasspathResourceScannerTest {

    @Test
    void scansDirectoryWithSuffixFilter(@TempDir Path dir) throws Exception {
        Files.createDirectories(dir.resolve("sub"));
        Files.writeString(dir.resolve("a.yml"), "k: 1");
        Files.writeString(dir.resolve("sub/b.yml"), "k: 2");
        Files.writeString(dir.resolve("c.txt"), "skip");

        var found = ClasspathResourceScanner.scanDirectory(dir, ".yml");
        assertEquals(List.of("a.yml", "sub/b.yml"), found);
    }

    @Test
    void scansOwnClassesFromClasspath() throws Exception {
        var found = ClasspathResourceScanner.scanClasspath(
                ClasspathResourceScanner.class.getClassLoader(), "com/msp/sys/resourcelist", ".class");
        assertTrue(found.stream().anyMatch(s -> s.endsWith("ClasspathResourceScanner.class")));
    }

    @Test
    void returnsEmptyForMissingDirectory(@TempDir Path dir) throws Exception {
        assertTrue(ClasspathResourceScanner.scanDirectory(dir.resolve("nope"), ".txt").isEmpty());
    }
}
