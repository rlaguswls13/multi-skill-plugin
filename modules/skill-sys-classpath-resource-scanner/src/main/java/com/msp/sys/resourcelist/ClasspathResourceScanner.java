package com.msp.sys.resourcelist;

import java.io.IOException;
import java.net.JarURLConnection;
import java.net.URI;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.List;
import java.util.Objects;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.stream.Stream;

/**
 * Scans classpath directories and JAR archives for resources matching a prefix and optional suffix.
 */
public final class ClasspathResourceScanner {

    private ClasspathResourceScanner() {}

    public static List<String> scanDirectory(Path rootDir, String suffix) throws IOException {
        Objects.requireNonNull(rootDir, "rootDir");
        if (!Files.isDirectory(rootDir)) return List.of();
        List<String> results = new ArrayList<>();
        try (Stream<Path> walk = Files.walk(rootDir)) {
            walk.filter(Files::isRegularFile).forEach(p -> {
                String rel = rootDir.relativize(p).toString().replace('\\', '/');
                if (suffix == null || suffix.isEmpty() || rel.endsWith(suffix)) {
                    results.add(rel);
                }
            });
        }
        Collections.sort(results);
        return results;
    }

    public static List<String> scanClasspath(ClassLoader classLoader, String prefix, String suffix) throws IOException {
        Objects.requireNonNull(classLoader, "classLoader");
        String normPrefix = prefix == null ? "" : prefix.replace('\\', '/');
        while (normPrefix.startsWith("/")) normPrefix = normPrefix.substring(1);

        List<String> found = new ArrayList<>();
        Enumeration<URL> urls = classLoader.getResources(normPrefix);
        while (urls.hasMoreElements()) {
            URL url = urls.nextElement();
            if ("file".equals(url.getProtocol())) {
                Path dir = Path.of(URI.create(url.toString()));
                for (String rel : scanDirectory(dir, suffix)) {
                    found.add(normPrefix.isEmpty() ? rel : normPrefix + "/" + rel);
                }
            } else if ("jar".equals(url.getProtocol())) {
                JarURLConnection conn = (JarURLConnection) url.openConnection();
                try (JarFile jf = conn.getJarFile()) {
                    Enumeration<JarEntry> entries = jf.entries();
                    while (entries.hasMoreElements()) {
                        JarEntry e = entries.nextElement();
                        if (!e.isDirectory() && e.getName().startsWith(normPrefix)
                                && (suffix == null || suffix.isEmpty() || e.getName().endsWith(suffix))) {
                            found.add(e.getName());
                        }
                    }
                }
            }
        }
        Collections.sort(found);
        return found;
    }
}
