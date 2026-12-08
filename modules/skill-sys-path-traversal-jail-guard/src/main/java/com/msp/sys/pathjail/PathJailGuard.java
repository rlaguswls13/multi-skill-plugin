package com.msp.sys.pathjail;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;

/**
 * Chroot-style path traversal guard confining all resolved file paths strictly inside
 * a canonical root directory.
 *
 * <p>Protects against:
 * <ul>
 *   <li>NUL byte injection ({@code \0})</li>
 *   <li>Parent traversal ({@code ../}, {@code ..\}) escaping root</li>
 *   <li>Absolute path escapes (Unix {@code /etc/passwd}, Windows {@code C:\...}, UNC {@code \\server\share})</li>
 *   <li>Symbolic link escapes (both leaf symlinks and intermediate directory symlinks)</li>
 * </ul>
 */
public final class PathJailGuard {

    private final Path realRoot;

    private PathJailGuard(Path realRoot) {
        this.realRoot = realRoot;
    }

    /**
     * Creates a new {@link PathJailGuard} anchored at an existing directory.
     *
     * @throws IOException              if the root directory cannot be canonicalized
     * @throws IllegalArgumentException if {@code rootDirectory} does not exist or is not a directory
     */
    public static PathJailGuard of(Path rootDirectory) throws IOException {
        Objects.requireNonNull(rootDirectory, "rootDirectory must not be null");
        if (!Files.exists(rootDirectory) || !Files.isDirectory(rootDirectory)) {
            throw new IllegalArgumentException("Jail root must be an existing directory: " + rootDirectory);
        }
        return new PathJailGuard(rootDirectory.toRealPath());
    }

    /**
     * Returns the canonicalized jail root path.
     */
    public Path root() {
        return realRoot;
    }

    /**
     * Resolves {@code relativePath} strictly inside the jail root.
     * Allows resolving {@code ""} or {@code "."} to the root directory itself.
     *
     * @throws PathTraversalException if the path attempts to escape the jail or contains forbidden constructs
     */
    public Path resolve(String relativePath) {
        return resolveInternal(relativePath, true);
    }

    /**
     * Resolves {@code relativePath} strictly as a descendant inside the jail root (rejecting the root itself).
     *
     * @throws PathTraversalException if the path escapes the jail or resolves to the root directory itself
     */
    public Path resolveStrictChild(String relativePath) {
        return resolveInternal(relativePath, false);
    }

    /**
     * Returns {@code true} if {@code relativePath} resolves safely inside the jail root without throwing.
     */
    public boolean isSafe(String relativePath) {
        try {
            resolveInternal(relativePath, true);
            return true;
        } catch (PathTraversalException ex) {
            return false;
        }
    }

    /**
     * Lists direct children of a safe directory inside the jail, sorted deterministically by file name,
     * excluding any symlink entries that point outside the jail root.
     */
    public List<Path> listSafeChildren(String relativeDir) throws IOException {
        Path dir = resolve(relativeDir);
        if (!Files.isDirectory(dir)) {
            throw new IllegalArgumentException("Resolved path is not a directory: " + relativeDir);
        }
        try (Stream<Path> stream = Files.list(dir)) {
            return stream
                    .filter(this::isRealPathInsideRoot)
                    .sorted(Comparator.comparing(p -> p.getFileName().toString()))
                    .toList();
        }
    }

    private Path resolveInternal(String relativePath, boolean allowRoot) {
        if (relativePath == null) {
            throw new PathTraversalException("NULL_PATH", null, "Path must not be null");
        }
        if (relativePath.indexOf('\0') >= 0) {
            throw new PathTraversalException("NULL_BYTE", relativePath, "Path contains NUL byte");
        }

        // Cross-platform defense: reject leading slashes, backslashes, UNC paths, and Windows drive prefixes (e.g. C:)
        if (relativePath.startsWith("/") || relativePath.startsWith("\\") || hasWindowsDrivePrefix(relativePath)) {
            throw new PathTraversalException("ABSOLUTE_PATH", relativePath,
                    "Absolute or drive-qualified path is forbidden: " + relativePath);
        }

        // Normalize backslashes to forward slashes so Windows-style "..\secret" is caught identically on Linux too
        String normalizedInput = relativePath.replace('\\', '/');

        final Path parsed;
        try {
            parsed = Path.of(normalizedInput);
        } catch (InvalidPathException ex) {
            throw new PathTraversalException("INVALID_PATH", relativePath, "Invalid path syntax: " + ex.getMessage());
        }

        if (parsed.isAbsolute()) {
            throw new PathTraversalException("ABSOLUTE_PATH", relativePath,
                    "Absolute path is forbidden: " + relativePath);
        }

        Path candidate = realRoot.resolve(parsed).normalize();
        if (!candidate.startsWith(realRoot)) {
            throw new PathTraversalException("TRAVERSAL_ESCAPE", relativePath,
                    "Path escapes jail root: " + relativePath);
        }
        if (!allowRoot && candidate.equals(realRoot)) {
            throw new PathTraversalException("ROOT_NOT_ALLOWED", relativePath,
                    "Path resolves to jail root itself: " + relativePath);
        }

        // Symlink escape verification: check every existing ancestor from root down to candidate
        verifyNoSymlinkEscape(candidate, relativePath);
        return candidate;
    }

    private void verifyNoSymlinkEscape(Path candidate, String originalRequest) {
        Path relative = realRoot.relativize(candidate);
        Path current = realRoot;

        for (Path segment : relative) {
            if (segment.toString().isEmpty()) {
                continue;
            }
            current = current.resolve(segment);
            if (Files.exists(current) || Files.isSymbolicLink(current)) {
                try {
                    Path realCurrent = current.toRealPath();
                    if (!realCurrent.startsWith(realRoot)) {
                        throw new PathTraversalException("SYMLINK_ESCAPE", originalRequest,
                                "Symbolic link escapes jail root: " + originalRequest);
                    }
                } catch (IOException ex) {
                    // Broken symlink or unreadable target inside jail: treat as unsafe escape
                    throw new PathTraversalException("SYMLINK_UNRESOLVABLE", originalRequest,
                            "Unable to resolve symbolic link safely: " + originalRequest);
                }
            } else {
                // Remaining segments do not exist yet; normalized prefix is already inside realRoot
                break;
            }
        }
    }

    private boolean isRealPathInsideRoot(Path path) {
        try {
            return path.toRealPath().startsWith(realRoot);
        } catch (IOException ex) {
            return false;
        }
    }

    private static boolean hasWindowsDrivePrefix(String path) {
        return path.length() >= 2
                && Character.isLetter(path.charAt(0))
                && path.charAt(1) == ':';
    }
}
