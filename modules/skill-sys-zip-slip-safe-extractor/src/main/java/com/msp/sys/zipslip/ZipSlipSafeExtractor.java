package com.msp.sys.zipslip;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Safely extracts ZIP archives while blocking Zip Slip directory traversal ({@code ../})
 * and enforcing entry count and total uncompressed byte limits against Zip Bombs.
 */
public final class ZipSlipSafeExtractor {

    public record Limits(int maxEntries, long maxTotalBytes) {
        public Limits {
            if (maxEntries <= 0 || maxTotalBytes <= 0) {
                throw new IllegalArgumentException("Limits must be positive");
            }
        }
    }

    private ZipSlipSafeExtractor() {}

    public static List<Path> extract(InputStream zipStream, Path targetDir, Limits limits) throws IOException {
        Objects.requireNonNull(zipStream, "zipStream");
        Objects.requireNonNull(targetDir, "targetDir");
        Objects.requireNonNull(limits, "limits");
        Path canonicalRoot = targetDir.toAbsolutePath().normalize();
        Files.createDirectories(canonicalRoot);

        List<Path> extracted = new ArrayList<>();
        int entries = 0;
        long totalBytes = 0L;
        byte[] buffer = new byte[8192];

        try (ZipInputStream zis = new ZipInputStream(zipStream)) {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                entries++;
                if (entries > limits.maxEntries()) {
                    throw new SecurityException("ZIP entry count exceeds limit: " + limits.maxEntries());
                }
                Path resolved = canonicalRoot.resolve(entry.getName()).normalize();
                if (!resolved.startsWith(canonicalRoot)) {
                    throw new SecurityException("Blocked Zip Slip path traversal: " + entry.getName());
                }
                if (entry.isDirectory()) {
                    Files.createDirectories(resolved);
                } else {
                    if (resolved.getParent() != null) Files.createDirectories(resolved.getParent());
                    try (OutputStream out = Files.newOutputStream(resolved)) {
                        int read;
                        while ((read = zis.read(buffer)) != -1) {
                            totalBytes += read;
                            if (totalBytes > limits.maxTotalBytes()) {
                                throw new SecurityException("ZIP uncompressed size exceeds limit: " + limits.maxTotalBytes());
                            }
                            out.write(buffer, 0, read);
                        }
                    }
                    extracted.add(resolved);
                }
                zis.closeEntry();
            }
        }
        return extracted;
    }
}
