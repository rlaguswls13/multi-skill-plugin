package com.msp.sys.globwalker;

import java.io.IOException;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.PathMatcher;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.Stream;

/**
 * Virtual-Thread parallel directory glob walker returning deterministic sorted relative paths (Pure Java 21).
 */
public final class ParallelFileGlobWalker {

    private ParallelFileGlobWalker() {
    }

    public static List<Path> walk(Path rootDir, String globPattern) throws IOException {
        Objects.requireNonNull(rootDir, "rootDir");
        Objects.requireNonNull(globPattern, "globPattern");
        if (!Files.isDirectory(rootDir)) {
            throw new IllegalArgumentException("Not a directory: " + rootDir);
        }
        String syntax = globPattern.startsWith("glob:") ? globPattern : "glob:" + globPattern;
        PathMatcher matcher = FileSystems.getDefault().getPathMatcher(syntax);
        ConcurrentLinkedQueue<Path> matches = new ConcurrentLinkedQueue<>();

        List<Path> topEntries;
        try (Stream<Path> s = Files.list(rootDir)) {
            topEntries = s.toList();
        }

        try (ExecutorService exec = Executors.newVirtualThreadPerTaskExecutor()) {
            List<Future<Void>> futures = new ArrayList<>();
            for (Path entry : topEntries) {
                Callable<Void> task = () -> {
                    if (Files.isDirectory(entry)) {
                        try (Stream<Path> walk = Files.walk(entry)) {
                            walk.filter(Files::isRegularFile).forEach(p -> {
                                Path rel = rootDir.relativize(p);
                                if (matcher.matches(rel)) matches.add(p);
                            });
                        }
                    } else if (Files.isRegularFile(entry)) {
                        Path rel = rootDir.relativize(entry);
                        if (matcher.matches(rel)) matches.add(entry);
                    }
                    return null;
                };
                futures.add(exec.submit(task));
            }
            for (Future<Void> f : futures) {
                try {
                    f.get();
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    throw new IOException("Glob walk interrupted", ie);
                } catch (ExecutionException ee) {
                    if (ee.getCause() instanceof IOException ioe) throw ioe;
                    throw new IOException("Glob walk failed", ee.getCause());
                }
            }
        }

        return matches.stream()
                .sorted(Comparator.comparing(p -> rootDir.relativize(p).toString().replace('\\', '/')))
                .toList();
    }
}
