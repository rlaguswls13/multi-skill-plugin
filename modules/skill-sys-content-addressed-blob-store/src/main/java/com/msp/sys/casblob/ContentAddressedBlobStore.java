package com.msp.sys.casblob;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Local SHA-256 content-addressed blob store using a 2-level sharded directory layout
 * ({@code <root>/aa/bb/<64-char-sha256-hex>}).
 *
 * <p>Provides automatic content deduplication, atomic temp-file writes, bit-rot integrity verification,
 * and strict hash validation to prevent path traversal.
 */
public final class ContentAddressedBlobStore {

    private static final Pattern SHA256_HEX_PATTERN = Pattern.compile("^[0-9a-f]{64}$");
    private static final HexFormat HEX = HexFormat.of();

    private final Path rootDirectory;

    private ContentAddressedBlobStore(Path rootDirectory) {
        this.rootDirectory = rootDirectory;
    }

    /**
     * Opens (and creates if absent) a content-addressed blob store at {@code rootDirectory}.
     */
    public static ContentAddressedBlobStore open(Path rootDirectory) throws IOException {
        Objects.requireNonNull(rootDirectory, "rootDirectory must not be null");
        Path normalized = rootDirectory.toAbsolutePath().normalize();
        Files.createDirectories(normalized);
        return new ContentAddressedBlobStore(normalized);
    }

    public Path rootDirectory() {
        return rootDirectory;
    }

    /**
     * Stores {@code data} under its SHA-256 hex digest. If an identical blob already exists,
     * the write is deduplicated and the existing digest is returned without rewriting.
     */
    public String put(byte[] data) throws IOException {
        Objects.requireNonNull(data, "data must not be null");
        String hash = sha256Hex(data);
        Path target = resolveValidatedPath(hash);
        if (Files.exists(target)) {
            return hash;
        }

        Path shardDir = target.getParent();
        Files.createDirectories(shardDir);
        Path tempFile = Files.createTempFile(shardDir, ".tmp-" + hash.substring(0, 8) + "-", ".blob");
        try {
            Files.write(tempFile, data);
            try {
                Files.move(tempFile, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(tempFile, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException | RuntimeException e) {
            try {
                Files.deleteIfExists(tempFile);
            } catch (IOException suppressed) {
                e.addSuppressed(suppressed);
            }
            throw e;
        }
        return hash;
    }

    /**
     * Convenience method to store UTF-8 text as a content-addressed blob.
     */
    public String putUtf8(String content) throws IOException {
        Objects.requireNonNull(content, "content must not be null");
        return put(content.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * Retrieves the raw bytes of the blob identified by {@code hash}, or {@link Optional#empty()} if absent.
     */
    public Optional<byte[]> get(String hash) throws IOException {
        Path target = blobPath(hash);
        if (!Files.isRegularFile(target)) {
            return Optional.empty();
        }
        return Optional.of(Files.readAllBytes(target));
    }

    /**
     * Checks whether a blob with the given SHA-256 hash exists in the store.
     */
    public boolean exists(String hash) {
        return Files.isRegularFile(blobPath(hash));
    }

    /**
     * Verifies that the blob exists on disk and its recomputed SHA-256 digest matches {@code hash}.
     * Returns {@code false} if the blob does not exist or has suffered corruption/bit-rot.
     */
    public boolean verify(String hash) throws IOException {
        String normalized = normalizeAndValidateHash(hash);
        Path target = resolveValidatedPath(normalized);
        if (!Files.isRegularFile(target)) {
            return false;
        }
        byte[] content = Files.readAllBytes(target);
        return normalized.equals(sha256Hex(content));
    }

    /**
     * Deletes the blob identified by {@code hash}.
     *
     * @return {@code true} if the blob existed and was deleted, {@code false} otherwise
     */
    public boolean delete(String hash) throws IOException {
        Path target = blobPath(hash);
        return Files.deleteIfExists(target);
    }

    /**
     * Returns the sharded filesystem path ({@code <root>/aa/bb/<hash>}) for a valid SHA-256 hash.
     */
    public Path blobPath(String hash) {
        String normalized = normalizeAndValidateHash(hash);
        return resolveValidatedPath(normalized);
    }

    /**
     * Lists all valid stored blob hashes in lexicographical order.
     */
    public List<String> listHashes() throws IOException {
        try (Stream<Path> walk = Files.walk(rootDirectory, 3)) {
            return walk
                    .filter(Files::isRegularFile)
                    .map(p -> p.getFileName().toString())
                    .filter(name -> SHA256_HEX_PATTERN.matcher(name).matches())
                    .sorted()
                    .toList();
        }
    }

    /**
     * Computes aggregate blob count and total stored bytes across the store.
     */
    public BlobStoreStats stats() throws IOException {
        long count = 0L;
        long totalBytes = 0L;
        try (Stream<Path> walk = Files.walk(rootDirectory, 3)) {
            for (Path p : walk.filter(Files::isRegularFile).toList()) {
                String name = p.getFileName().toString();
                if (SHA256_HEX_PATTERN.matcher(name).matches()) {
                    count++;
                    totalBytes += Files.size(p);
                }
            }
        }
        return new BlobStoreStats(count, totalBytes);
    }

    /**
     * Computes the lowercase 64-character SHA-256 hex digest of {@code data}.
     */
    public static String sha256Hex(byte[] data) {
        Objects.requireNonNull(data, "data must not be null");
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HEX.formatHex(md.digest(data));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 algorithm unavailable in JVM", e);
        }
    }

    private Path resolveValidatedPath(String normalizedHash) {
        String shard1 = normalizedHash.substring(0, 2);
        String shard2 = normalizedHash.substring(2, 4);
        return rootDirectory.resolve(shard1).resolve(shard2).resolve(normalizedHash);
    }

    private static String normalizeAndValidateHash(String hash) {
        if (hash == null) {
            throw new IllegalArgumentException("hash must not be null");
        }
        String normalized = hash.trim().toLowerCase(Locale.ROOT);
        if (!SHA256_HEX_PATTERN.matcher(normalized).matches()) {
            throw new IllegalArgumentException("Invalid SHA-256 hex hash: " + hash);
        }
        return normalized;
    }
}
