package com.msp.sys.pathjail;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PathJailGuardTest {

    @Test
    void resolvesValidRelativePathsInsideRoot(@TempDir Path tempDir) throws IOException {
        PathJailGuard guard = PathJailGuard.of(tempDir);

        Path resolved = guard.resolve("docs/2026/../readme.txt");
        assertEquals(guard.root().resolve("docs").resolve("readme.txt"), resolved);
        assertTrue(guard.isSafe("docs/readme.txt"));
        assertEquals(guard.root(), guard.resolve("."));
        assertEquals(guard.root(), guard.resolve(""));
    }

    @Test
    void blocksParentDirectoryTraversalEscapes(@TempDir Path tempDir) throws IOException {
        PathJailGuard guard = PathJailGuard.of(tempDir);

        PathTraversalException ex1 = assertThrows(PathTraversalException.class, () -> guard.resolve("../secret.txt"));
        assertEquals("TRAVERSAL_ESCAPE", ex1.reason());

        PathTraversalException ex2 = assertThrows(PathTraversalException.class, () -> guard.resolve("a/b/../../../etc/passwd"));
        assertEquals("TRAVERSAL_ESCAPE", ex2.reason());

        PathTraversalException ex3 = assertThrows(PathTraversalException.class, () -> guard.resolve("..\\windows\\win.ini"));
        assertEquals("TRAVERSAL_ESCAPE", ex3.reason());

        assertFalse(guard.isSafe("../outside"));
    }

    @Test
    void blocksNullByteInjection(@TempDir Path tempDir) throws IOException {
        PathJailGuard guard = PathJailGuard.of(tempDir);

        PathTraversalException ex = assertThrows(PathTraversalException.class,
                () -> guard.resolve("avatar.png\0.txt"));
        assertEquals("NULL_BYTE", ex.reason());
        assertFalse(guard.isSafe("valid\0path"));
    }

    @Test
    void blocksAbsoluteAndDriveQualifiedPathsCrossPlatform(@TempDir Path tempDir) throws IOException {
        PathJailGuard guard = PathJailGuard.of(tempDir);

        assertEquals("ABSOLUTE_PATH",
                assertThrows(PathTraversalException.class, () -> guard.resolve("/etc/passwd")).reason());
        assertEquals("ABSOLUTE_PATH",
                assertThrows(PathTraversalException.class, () -> guard.resolve("C:\\Windows\\System32")).reason());
        assertEquals("ABSOLUTE_PATH",
                assertThrows(PathTraversalException.class, () -> guard.resolve("D:relative-drive.txt")).reason());
        assertEquals("ABSOLUTE_PATH",
                assertThrows(PathTraversalException.class, () -> guard.resolve("\\\\fileserver\\share\\doc")).reason());
    }

    @Test
    void strictChildRejectsRootItself(@TempDir Path tempDir) throws IOException {
        PathJailGuard guard = PathJailGuard.of(tempDir);

        PathTraversalException ex = assertThrows(PathTraversalException.class, () -> guard.resolveStrictChild("."));
        assertEquals("ROOT_NOT_ALLOWED", ex.reason());
        assertEquals(guard.root().resolve("child.txt"), guard.resolveStrictChild("child.txt"));
    }

    @Test
    void listSafeChildrenReturnsSortedEntries(@TempDir Path tempDir) throws IOException {
        PathJailGuard guard = PathJailGuard.of(tempDir);
        Path sub = tempDir.resolve("uploads");
        Files.createDirectories(sub);
        Files.writeString(sub.resolve("zeta.txt"), "z");
        Files.writeString(sub.resolve("alpha.txt"), "a");
        Files.writeString(sub.resolve("mid.txt"), "m");

        List<String> names = guard.listSafeChildren("uploads").stream()
                .map(p -> p.getFileName().toString())
                .toList();

        assertEquals(List.of("alpha.txt", "mid.txt", "zeta.txt"), names);
        assertThrows(PathTraversalException.class, () -> guard.listSafeChildren("../outside"));
    }

    @Test
    void blocksSymlinkEscapeOutsideRootWhenSupported(@TempDir Path tempDir) throws IOException {
        Path jailRoot = Files.createDirectories(tempDir.resolve("jail"));
        Path outsideSecret = Files.writeString(tempDir.resolve("outside-secret.txt"), "top-secret");
        Path outsideDir = Files.createDirectories(tempDir.resolve("outside-dir"));
        Path linkToFile = jailRoot.resolve("evil-link.txt");
        Path linkToDir = jailRoot.resolve("evil-dir");

        try {
            Files.createSymbolicLink(linkToFile, outsideSecret);
            Files.createSymbolicLink(linkToDir, outsideDir);
        } catch (UnsupportedOperationException | IOException | SecurityException ex) {
            Assumptions.assumeTrue(false, "Symlink creation not permitted in this environment: " + ex.getMessage());
        }

        PathJailGuard guard = PathJailGuard.of(jailRoot);

        PathTraversalException fileEx = assertThrows(PathTraversalException.class,
                () -> guard.resolve("evil-link.txt"));
        assertEquals("SYMLINK_ESCAPE", fileEx.reason());

        PathTraversalException dirEx = assertThrows(PathTraversalException.class,
                () -> guard.resolve("evil-dir/new-file.txt"));
        assertEquals("SYMLINK_ESCAPE", dirEx.reason());
    }

    @Test
    void rejectsNonExistentOrNonDirectoryRoot(@TempDir Path tempDir) throws IOException {
        Path file = Files.writeString(tempDir.resolve("not-a-dir.txt"), "x");
        assertThrows(IllegalArgumentException.class, () -> PathJailGuard.of(file));
        assertThrows(IllegalArgumentException.class, () -> PathJailGuard.of(tempDir.resolve("missing")));
    }
}
