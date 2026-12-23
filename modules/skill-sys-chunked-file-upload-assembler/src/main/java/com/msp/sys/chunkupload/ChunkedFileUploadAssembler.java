package com.msp.sys.chunkupload;

import java.io.*;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;

/**
 * Pure Java 21 resumable chunked file upload assembler with out-of-order chunk staging, missing-chunk query, and SHA-256 verification.
 */
public final class ChunkedFileUploadAssembler {

    public record AssemblyResult(Path targetFile, long totalBytes, String sha256Hex) {}

    private final Path stagingDir;
    private final int totalChunks;
    private final Set<Integer> received = new TreeSet<>();

    public ChunkedFileUploadAssembler(Path stagingDir, int totalChunks) throws IOException {
        if (stagingDir == null || totalChunks <= 0) throw new IllegalArgumentException("Invalid staging parameters");
        this.stagingDir = stagingDir;
        this.totalChunks = totalChunks;
        Files.createDirectories(stagingDir);
    }

    public synchronized void acceptChunk(int chunkIndex, byte[] data) throws IOException {
        if (chunkIndex < 0 || chunkIndex >= totalChunks) {
            throw new IllegalArgumentException("Chunk index out of range: " + chunkIndex);
        }
        Files.write(chunkPath(chunkIndex), data);
        received.add(chunkIndex);
    }

    public synchronized List<Integer> missingChunks() {
        List<Integer> missing = new ArrayList<>();
        for (int i = 0; i < totalChunks; i++) {
            if (!received.contains(i)) missing.add(i);
        }
        return missing;
    }

    public synchronized boolean isComplete() {
        return received.size() == totalChunks;
    }

    public synchronized AssemblyResult assemble(Path targetFile, String expectedSha256Hex) throws IOException {
        if (!isComplete()) throw new IllegalStateException("Upload incomplete; missing chunks: " + missingChunks());
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            long totalBytes = 0;
            if (targetFile.getParent() != null) Files.createDirectories(targetFile.getParent());
            try (OutputStream out = Files.newOutputStream(targetFile)) {
                for (int i = 0; i < totalChunks; i++) {
                    byte[] part = Files.readAllBytes(chunkPath(i));
                    md.update(part);
                    out.write(part);
                    totalBytes += part.length;
                }
            }
            String hex = HexFormat.of().formatHex(md.digest());
            if (expectedSha256Hex != null && !expectedSha256Hex.equalsIgnoreCase(hex)) {
                Files.deleteIfExists(targetFile);
                throw new IOException("SHA-256 mismatch: expected=" + expectedSha256Hex + " actual=" + hex);
            }
            return new AssemblyResult(targetFile, totalBytes, hex);
        } catch (IOException e) {
            throw e;
        } catch (Exception e) {
            throw new IOException(e);
        }
    }

    private Path chunkPath(int idx) {
        return stagingDir.resolve("chunk-" + idx + ".part");
    }
}
