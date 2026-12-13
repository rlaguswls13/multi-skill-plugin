package com.msp.sys.dirsync;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.nio.file.attribute.FileTime;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Predicate;
import java.util.stream.Stream;

/**
 * Compares source and target directory trees by normalized relative path, file size,
 * modification timestamp, and SHA-256 content hash, producing a deterministic {@link SyncPlan}
 * and optional {@link #apply(SyncPlan)} incremental sync executor.
 */
public final class DirectoryTreeDiffSync {

    private static final int HASH_BUFFER_SIZE = 8192;

    private DirectoryTreeDiffSync() {
    }

    public static SyncPlan plan(Path sourceDir, Path targetDir) throws IOException {
        return plan(sourceDir, targetDir, SyncOptions.defaults());
    }

    public static SyncPlan plan(Path sourceDir, Path targetDir, SyncOptions options) throws IOException {
        Objects.requireNonNull(sourceDir, "sourceDir must not be null");
        Objects.requireNonNull(targetDir, "targetDir must not be null");
        Objects.requireNonNull(options, "options must not be null");

        if (!Files.isDirectory(sourceDir)) {
            throw new IOException("Source directory does not exist or is not a directory: " + sourceDir);
        }
        if (Files.exists(targetDir) && !Files.isDirectory(targetDir)) {
            throw new IOException("Target path exists and is not a directory: " + targetDir);
        }

        Map<String, FileMeta> sourceFiles = scanDirectory(sourceDir, options.pathFilter());
        Map<String, FileMeta> targetFiles = Files.isDirectory(targetDir)
                ? scanDirectory(targetDir, options.pathFilter())
                : Map.of();

        Set<String> allPaths = new TreeSet<>();
        allPaths.addAll(sourceFiles.keySet());
        allPaths.addAll(targetFiles.keySet());

        List<SyncAction> actions = new ArrayList<>(allPaths.size());
        for (String relPath : allPaths) {
            FileMeta src = sourceFiles.get(relPath);
            FileMeta tgt = targetFiles.get(relPath);

            if (src != null && tgt == null) {
                actions.add(new SyncAction(SyncActionType.ADD, relPath, src.size(), -1L, "new_file"));
            } else if (src == null && tgt != null) {
                if (options.deleteOrphans()) {
                    actions.add(new SyncAction(SyncActionType.DELETE, relPath, -1L, tgt.size(), "target_only"));
                }
            } else if (src != null) {
                actions.add(compareExisting(relPath, src, tgt, options.mode()));
            }
        }

        return new SyncPlan(sourceDir, targetDir, options.preserveTimestamps(), actions);
    }

    public static SyncApplyResult apply(SyncPlan plan) throws IOException {
        Objects.requireNonNull(plan, "plan must not be null");
        Files.createDirectories(plan.targetDir());

        int added = 0;
        int updated = 0;
        int deleted = 0;
        long bytesCopied = 0L;

        for (SyncAction action : plan.actions()) {
            Path srcPath = resolveNormalized(plan.sourceDir(), action.relativePath());
            Path tgtPath = resolveNormalized(plan.targetDir(), action.relativePath());

            switch (action.type()) {
                case ADD -> {
                    copyFile(srcPath, tgtPath, plan.preserveTimestamps());
                    added++;
                    bytesCopied += Math.max(0L, action.sourceSize());
                }
                case UPDATE -> {
                    copyFile(srcPath, tgtPath, plan.preserveTimestamps());
                    updated++;
                    bytesCopied += Math.max(0L, action.sourceSize());
                }
                case DELETE -> {
                    if (Files.deleteIfExists(tgtPath)) {
                        deleted++;
                    }
                }
                case UNCHANGED -> {
                    // No-op
                }
            }
        }

        return new SyncApplyResult(added, updated, deleted, bytesCopied);
    }

    private static SyncAction compareExisting(String relPath, FileMeta src, FileMeta tgt, SyncMode mode)
            throws IOException {
        if (src.size() != tgt.size()) {
            return new SyncAction(SyncActionType.UPDATE, relPath, src.size(), tgt.size(), "size_changed");
        }

        return switch (mode) {
            case METADATA_FAST -> {
                if (src.lastModifiedMillis() == tgt.lastModifiedMillis()) {
                    yield new SyncAction(SyncActionType.UNCHANGED, relPath, src.size(), tgt.size(), "identical");
                }
                yield new SyncAction(SyncActionType.UPDATE, relPath, src.size(), tgt.size(), "mtime_changed");
            }
            case CONTENT_HASH -> {
                if (Arrays.equals(sha256(src.path()), sha256(tgt.path()))) {
                    yield new SyncAction(SyncActionType.UNCHANGED, relPath, src.size(), tgt.size(), "identical");
                }
                yield new SyncAction(SyncActionType.UPDATE, relPath, src.size(), tgt.size(), "hash_changed");
            }
            case HYBRID -> {
                if (src.lastModifiedMillis() == tgt.lastModifiedMillis()) {
                    yield new SyncAction(SyncActionType.UNCHANGED, relPath, src.size(), tgt.size(), "identical");
                }
                if (Arrays.equals(sha256(src.path()), sha256(tgt.path()))) {
                    yield new SyncAction(SyncActionType.UNCHANGED, relPath, src.size(), tgt.size(), "identical");
                }
                yield new SyncAction(SyncActionType.UPDATE, relPath, src.size(), tgt.size(), "hash_changed");
            }
        };
    }

    private static Map<String, FileMeta> scanDirectory(Path root, Predicate<String> pathFilter) throws IOException {
        Map<String, FileMeta> files = new TreeMap<>();
        try (Stream<Path> walk = Files.walk(root)) {
            List<Path> regularFiles = walk.filter(Files::isRegularFile).toList();
            for (Path p : regularFiles) {
                String rel = normalizeRelativePath(root.relativize(p));
                if (!pathFilter.test(rel)) {
                    continue;
                }
                BasicFileAttributes attrs = Files.readAttributes(p, BasicFileAttributes.class);
                files.put(rel, new FileMeta(p, attrs.size(), attrs.lastModifiedTime().toMillis()));
            }
        }
        return files;
    }

    private static void copyFile(Path src, Path tgt, boolean preserveTimestamps) throws IOException {
        Path parent = tgt.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        Files.copy(src, tgt, StandardCopyOption.REPLACE_EXISTING);
        if (preserveTimestamps) {
            FileTime mtime = Files.getLastModifiedTime(src);
            Files.setLastModifiedTime(tgt, mtime);
        }
    }

    private static byte[] sha256(Path file) throws IOException {
        MessageDigest digest;
        try {
            digest = MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 algorithm unavailable", e);
        }
        byte[] buffer = new byte[HASH_BUFFER_SIZE];
        try (InputStream in = Files.newInputStream(file)) {
            int read;
            while ((read = in.read(buffer)) != -1) {
                digest.update(buffer, 0, read);
            }
        }
        return digest.digest();
    }

    private static String normalizeRelativePath(Path relative) {
        return relative.toString().replace('\\', '/');
    }

    private static Path resolveNormalized(Path root, String relativePath) {
        Path resolved = root;
        for (String segment : relativePath.split("/")) {
            resolved = resolved.resolve(segment);
        }
        return resolved;
    }

    private record FileMeta(Path path, long size, long lastModifiedMillis) {
    }
}
