package com.msp.sys.dedup;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.channels.SeekableByteChannel;
import java.nio.file.FileVisitOption;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Stream;

/**
 * High-speed 3-stage duplicate file detector:
 * <ol>
 *   <li><b>Stage 1 (File Size)</b>: Groups regular files by exact byte size, discarding unique sizes immediately.</li>
 *   <li><b>Stage 2 (Partial Head + Tail SHA-256)</b>: Hashes the first {@code N} and last {@code N} bytes of each
 *       size-collision candidate, pruning non-matching files without reading full file bodies.</li>
 *   <li><b>Stage 3 (Full SHA-256)</b>: Streams full SHA-256 digests only for remaining candidates to confirm
 *       100% byte-identical duplicate groups and calculate reclaimable disk space.</li>
 * </ol>
 */
public final class DuplicateFileFinder {

    private static final int FULL_HASH_BUFFER_SIZE = 8192;
    private static final HexFormat HEX = HexFormat.of();

    private DuplicateFileFinder() {
    }

    public static DuplicateScanReport scan(Path rootDirectory) throws IOException {
        return scan(List.of(Objects.requireNonNull(rootDirectory, "rootDirectory must not be null")),
                DuplicateFinderOptions.defaults());
    }

    public static DuplicateScanReport scan(Path rootDirectory, DuplicateFinderOptions options) throws IOException {
        return scan(List.of(Objects.requireNonNull(rootDirectory, "rootDirectory must not be null")), options);
    }

    public static DuplicateScanReport scan(List<Path> rootDirectories, DuplicateFinderOptions options)
            throws IOException {
        Objects.requireNonNull(rootDirectories, "rootDirectories must not be null");
        Objects.requireNonNull(options, "options must not be null");
        if (rootDirectories.isEmpty()) {
            throw new IllegalArgumentException("rootDirectories must not be empty");
        }

        // Stage 1: Group regular files by byte size
        Map<Long, List<Path>> bySize = new HashMap<>();
        Set<Path> seenCanonical = new LinkedHashSet<>();
        long totalScanned = 0L;

        FileVisitOption[] visitOptions = options.followSymlinks()
                ? new FileVisitOption[]{FileVisitOption.FOLLOW_LINKS}
                : new FileVisitOption[0];

        for (Path root : rootDirectories) {
            Objects.requireNonNull(root, "root directory entry must not be null");
            if (!Files.isDirectory(root)) {
                throw new IOException("Root path does not exist or is not a directory: " + root);
            }
            try (Stream<Path> walk = Files.walk(root, visitOptions)) {
                List<Path> files = walk.filter(Files::isRegularFile).toList();
                for (Path file : files) {
                    Path normalized = file.toAbsolutePath().normalize();
                    if (!seenCanonical.add(normalized)) {
                        continue;
                    }
                    long size = Files.size(normalized);
                    if (size < options.minFileSizeBytes()) {
                        continue;
                    }
                    totalScanned++;
                    bySize.computeIfAbsent(size, k -> new ArrayList<>()).add(normalized);
                }
            }
        }

        List<Map.Entry<Long, List<Path>>> sizeCandidates = bySize.entrySet().stream()
                .filter(e -> e.getValue().size() >= 2)
                .toList();

        // Stage 2: Partial head + tail SHA-256 hash
        int partialCandidateGroups = 0;
        int fullHashesComputed = 0;
        List<DuplicateGroup> duplicateGroups = new ArrayList<>();

        for (Map.Entry<Long, List<Path>> sizeEntry : sizeCandidates) {
            long fileSize = sizeEntry.getKey();
            Map<String, List<Path>> byPartialHash = new HashMap<>();
            for (Path file : sizeEntry.getValue()) {
                String partialHash = computePartialHash(file, fileSize, options.partialHashSampleBytes());
                byPartialHash.computeIfAbsent(partialHash, k -> new ArrayList<>()).add(file);
            }

            // Stage 3: Full SHA-256 verification on partial-hash collisions
            for (List<Path> partialGroup : byPartialHash.values()) {
                if (partialGroup.size() < 2) {
                    continue;
                }
                partialCandidateGroups++;

                Map<String, List<Path>> byFullHash = new HashMap<>();
                for (Path file : partialGroup) {
                    String fullHash = computeFullSha256(file);
                    fullHashesComputed++;
                    byFullHash.computeIfAbsent(fullHash, k -> new ArrayList<>()).add(file);
                }

                for (Map.Entry<String, List<Path>> dupEntry : byFullHash.entrySet()) {
                    if (dupEntry.getValue().size() >= 2) {
                        List<Path> sortedPaths = dupEntry.getValue().stream()
                                .sorted(Comparator.comparing(p -> p.toString().replace('\\', '/')))
                                .toList();
                        duplicateGroups.add(new DuplicateGroup(dupEntry.getKey(), fileSize, sortedPaths));
                    }
                }
            }
        }

        duplicateGroups.sort(
                Comparator.comparingLong(DuplicateGroup::reclaimableBytes).reversed()
                        .thenComparing(DuplicateGroup::sha256)
        );

        return new DuplicateScanReport(
                totalScanned,
                sizeCandidates.size(),
                partialCandidateGroups,
                fullHashesComputed,
                duplicateGroups
        );
    }

    private static String computePartialHash(Path file, long fileSize, int sampleBytes) throws IOException {
        MessageDigest digest = newSha256();
        try (SeekableByteChannel channel = Files.newByteChannel(file, StandardOpenOption.READ)) {
            int headLen = (int) Math.min(fileSize, sampleBytes);
            if (headLen > 0) {
                readRangeIntoDigest(channel, 0L, headLen, digest);
            }
            if (fileSize > sampleBytes) {
                long tailStart = Math.max(headLen, fileSize - sampleBytes);
                int tailLen = (int) (fileSize - tailStart);
                if (tailLen > 0) {
                    readRangeIntoDigest(channel, tailStart, tailLen, digest);
                }
            }
        }
        return HEX.formatHex(digest.digest());
    }

    private static void readRangeIntoDigest(
            SeekableByteChannel channel,
            long position,
            int length,
            MessageDigest digest
    ) throws IOException {
        channel.position(position);
        ByteBuffer buf = ByteBuffer.allocate(Math.min(length, FULL_HASH_BUFFER_SIZE));
        int remaining = length;
        while (remaining > 0) {
            buf.clear();
            if (remaining < buf.capacity()) {
                buf.limit(remaining);
            }
            int read = channel.read(buf);
            if (read <= 0) {
                break;
            }
            buf.flip();
            digest.update(buf.array(), 0, read);
            remaining -= read;
        }
    }

    private static String computeFullSha256(Path file) throws IOException {
        MessageDigest digest = newSha256();
        byte[] buf = new byte[FULL_HASH_BUFFER_SIZE];
        try (InputStream in = Files.newInputStream(file)) {
            int read;
            while ((read = in.read(buf)) != -1) {
                digest.update(buf, 0, read);
            }
        }
        return HEX.formatHex(digest.digest());
    }

    private static MessageDigest newSha256() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 algorithm unavailable", e);
        }
    }
}
