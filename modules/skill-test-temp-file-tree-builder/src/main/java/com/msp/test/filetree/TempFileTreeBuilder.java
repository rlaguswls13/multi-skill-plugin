package com.msp.test.filetree;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Stream;

/**
 * Declarative test DSL that materializes a temporary directory and file tree on disk
 * and recursively deletes all created files on {@link TempTree#close()}.
 */
public final class TempFileTreeBuilder {

    public static final class TempTree implements AutoCloseable {
        private final Path root;

        TempTree(Path root) {
            this.root = root;
        }

        public Path root() {
            return root;
        }

        public Path resolve(String relativePath) {
            return root.resolve(relativePath);
        }

        @Override
        public void close() throws IOException {
            if (Files.exists(root)) {
                try (Stream<Path> walk = Files.walk(root)) {
                    walk.sorted(Comparator.reverseOrder()).forEach(p -> {
                        try {
                            Files.deleteIfExists(p);
                        } catch (IOException e) {
                            throw new UncheckedIOException(e);
                        }
                    });
                }
            }
        }
    }

    private final List<String> dirs = new ArrayList<>();
    private final Map<String, byte[]> files = new LinkedHashMap<>();

    public TempFileTreeBuilder dir(String relativePath) {
        dirs.add(validateRelative(relativePath));
        return this;
    }

    public TempFileTreeBuilder file(String relativePath, String utf8Content) {
        Objects.requireNonNull(utf8Content, "utf8Content cannot be null");
        files.put(validateRelative(relativePath), utf8Content.getBytes(StandardCharsets.UTF_8));
        return this;
    }

    public TempFileTreeBuilder binaryFile(String relativePath, byte[] bytes) {
        Objects.requireNonNull(bytes, "bytes cannot be null");
        files.put(validateRelative(relativePath), bytes.clone());
        return this;
    }

    public TempTree build(String prefix) throws IOException {
        Path root = Files.createTempDirectory(prefix == null ? "msp-tree-" : prefix);
        for (String d : dirs) {
            Files.createDirectories(root.resolve(d));
        }
        for (var entry : files.entrySet()) {
            Path target = root.resolve(entry.getKey());
            if (target.getParent() != null) {
                Files.createDirectories(target.getParent());
            }
            Files.write(target, entry.getValue());
        }
        return new TempTree(root);
    }

    private static String validateRelative(String path) {
        Objects.requireNonNull(path, "path cannot be null");
        if (path.isBlank() || path.startsWith("/") || path.startsWith("\\") || path.contains("..")) {
            throw new IllegalArgumentException("Path must be safe relative path: " + path);
        }
        return path;
    }
}
