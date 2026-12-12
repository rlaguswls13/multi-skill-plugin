package com.msp.sys.sstable;

import java.io.EOFException;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Immutable SSTable reader backed by a sparse in-memory index and positional {@link FileChannel} reads.
 * Supports binary-search point lookups, tombstone detection, and sorted range scans.
 */
public final class SstableReader implements AutoCloseable {

    private final FileChannel channel;
    private final long indexOffset;
    private final SstableMetadata metadata;
    private final List<SparseIndexEntry> sparseIndex;
    private boolean closed;

    private SstableReader(
            FileChannel channel,
            long indexOffset,
            SstableMetadata metadata,
            List<SparseIndexEntry> sparseIndex
    ) {
        this.channel = channel;
        this.indexOffset = indexOffset;
        this.metadata = metadata;
        this.sparseIndex = sparseIndex;
    }

    /**
     * Opens an SSTable file, validates its footer, and loads its sparse index into memory.
     */
    public static SstableReader open(Path sstableFile) throws IOException {
        Objects.requireNonNull(sstableFile, "sstableFile must not be null");
        FileChannel channel = FileChannel.open(sstableFile, StandardOpenOption.READ);
        try {
            long fileSize = channel.size();
            if (fileSize < SstableWriter.FOOTER_SIZE) {
                throw new IOException("Invalid SSTable file (smaller than footer): " + sstableFile);
            }

            ByteBuffer footer = ByteBuffer.allocate(SstableWriter.FOOTER_SIZE);
            readFully(channel, footer, fileSize - SstableWriter.FOOTER_SIZE);
            footer.flip();

            long indexOffset = footer.getLong();
            long entryCount = footer.getLong();
            int sparseIndexInterval = footer.getInt();
            int version = footer.getInt();
            int magic = footer.getInt();

            if (magic != SstableWriter.MAGIC) {
                throw new IOException("Invalid SSTable magic: 0x" + Integer.toHexString(magic));
            }
            if (version != SstableWriter.VERSION) {
                throw new IOException("Unsupported SSTable version: " + version);
            }
            if (indexOffset < 0 || indexOffset > fileSize - SstableWriter.FOOTER_SIZE || entryCount < 0
                    || sparseIndexInterval < 1) {
                throw new IOException("Corrupted SSTable footer metadata in " + sstableFile);
            }

            List<SparseIndexEntry> index = loadSparseIndex(channel, indexOffset, fileSize - SstableWriter.FOOTER_SIZE);
            SstableMetadata metadata = new SstableMetadata(
                    sstableFile,
                    entryCount,
                    index.size(),
                    sparseIndexInterval,
                    fileSize
            );
            return new SstableReader(channel, indexOffset, metadata, index);
        } catch (IOException | RuntimeException e) {
            try {
                channel.close();
            } catch (IOException suppressed) {
                e.addSuppressed(suppressed);
            }
            throw e;
        }
    }

    /**
     * Performs a binary-search lookup for {@code key}, returning {@link Optional#empty()} if the key
     * is absent or marked with a tombstone.
     */
    public synchronized Optional<byte[]> get(String key) throws IOException {
        return lookup(key).valueOptional();
    }

    /**
     * Performs a binary-search lookup for {@code key}, distinguishing live values, tombstones, and misses.
     */
    public synchronized SstableLookup lookup(String key) throws IOException {
        ensureOpen();
        Objects.requireNonNull(key, "key must not be null");
        if (sparseIndex.isEmpty()) {
            return SstableLookup.notFound();
        }

        int blockIdx = findFloorIndex(key);
        if (blockIdx < 0) {
            return SstableLookup.notFound();
        }

        long pos = sparseIndex.get(blockIdx).offset;
        long limit = (blockIdx + 1 < sparseIndex.size())
                ? sparseIndex.get(blockIdx + 1).offset
                : indexOffset;

        while (pos < limit) {
            RawEntry raw = readEntryAt(pos);
            int cmp = raw.entry.key().compareTo(key);
            if (cmp == 0) {
                return raw.entry.tombstone()
                        ? SstableLookup.tombstone()
                        : SstableLookup.found(raw.entry.value());
            }
            if (cmp > 0) {
                return SstableLookup.notFound();
            }
            pos = raw.nextOffset;
        }
        return SstableLookup.notFound();
    }

    /**
     * Scans live entries in {@code [startKeyInclusive, endKeyExclusive)} in sorted key order.
     * Passing {@code null} for either bound means unbounded on that side.
     */
    public synchronized List<SstableEntry> rangeScan(String startKeyInclusive, String endKeyExclusive)
            throws IOException {
        return rangeScan(startKeyInclusive, endKeyExclusive, false);
    }

    /**
     * Scans entries in {@code [startKeyInclusive, endKeyExclusive)} in sorted key order,
     * optionally including deletion tombstones.
     */
    public synchronized List<SstableEntry> rangeScan(
            String startKeyInclusive,
            String endKeyExclusive,
            boolean includeTombstones
    ) throws IOException {
        ensureOpen();
        List<SstableEntry> results = new ArrayList<>();
        if (sparseIndex.isEmpty()) {
            return results;
        }
        if (startKeyInclusive != null && endKeyExclusive != null
                && startKeyInclusive.compareTo(endKeyExclusive) >= 0) {
            return results;
        }

        long pos;
        if (startKeyInclusive == null) {
            pos = 0L;
        } else {
            int floorIdx = findFloorIndex(startKeyInclusive);
            pos = floorIdx < 0 ? 0L : sparseIndex.get(floorIdx).offset;
        }

        while (pos < indexOffset) {
            RawEntry raw = readEntryAt(pos);
            String k = raw.entry.key();
            if (endKeyExclusive != null && k.compareTo(endKeyExclusive) >= 0) {
                break;
            }
            if (startKeyInclusive == null || k.compareTo(startKeyInclusive) >= 0) {
                if (includeTombstones || !raw.entry.tombstone()) {
                    results.add(raw.entry);
                }
            }
            pos = raw.nextOffset;
        }
        return results;
    }

    public SstableMetadata metadata() {
        return metadata;
    }

    @Override
    public synchronized void close() throws IOException {
        if (!closed) {
            closed = true;
            channel.close();
        }
    }

    private void ensureOpen() {
        if (closed) {
            throw new IllegalStateException("SstableReader is already closed: " + metadata.path());
        }
    }

    /**
     * Binary search returning the largest index {@code i} with {@code sparseIndex.get(i).key <= target},
     * or {@code -1} if {@code target} is smaller than the very first key.
     */
    private int findFloorIndex(String target) {
        int lo = 0;
        int hi = sparseIndex.size() - 1;
        int ans = -1;
        while (lo <= hi) {
            int mid = (lo + hi) >>> 1;
            int cmp = sparseIndex.get(mid).key.compareTo(target);
            if (cmp <= 0) {
                ans = mid;
                lo = mid + 1;
            } else {
                hi = mid - 1;
            }
        }
        return ans;
    }

    private RawEntry readEntryAt(long offset) throws IOException {
        long pos = offset;
        int keyLen = readIntAt(pos);
        pos += 4L;
        if (keyLen < 0 || pos + keyLen + 5L > indexOffset) {
            throw new IOException("Corrupted SSTable entry key length at offset " + offset);
        }

        byte[] keyBytes = readBytesAt(pos, keyLen);
        pos += keyLen;
        String key = new String(keyBytes, StandardCharsets.UTF_8);

        ByteBuffer flagAndValLen = ByteBuffer.allocate(5);
        readFully(channel, flagAndValLen, pos);
        flagAndValLen.flip();
        byte flag = flagAndValLen.get();
        int valLen = flagAndValLen.getInt();
        pos += 5L;

        if (flag == SstableWriter.FLAG_TOMBSTONE) {
            return new RawEntry(SstableEntry.deleted(key), pos);
        }
        if (flag != SstableWriter.FLAG_LIVE || valLen < 0 || pos + valLen > indexOffset) {
            throw new IOException("Corrupted SSTable entry value metadata at offset " + offset);
        }
        byte[] valBytes = valLen == 0 ? new byte[0] : readBytesAt(pos, valLen);
        pos += valLen;
        return new RawEntry(SstableEntry.live(key, valBytes), pos);
    }

    private int readIntAt(long offset) throws IOException {
        ByteBuffer buf = ByteBuffer.allocate(4);
        readFully(channel, buf, offset);
        buf.flip();
        return buf.getInt();
    }

    private byte[] readBytesAt(long offset, int length) throws IOException {
        byte[] bytes = new byte[length];
        readFully(channel, ByteBuffer.wrap(bytes), offset);
        return bytes;
    }

    private static List<SparseIndexEntry> loadSparseIndex(
            FileChannel channel,
            long indexOffset,
            long footerStart
    ) throws IOException {
        int indexSectionSize = Math.toIntExact(footerStart - indexOffset);
        ByteBuffer buf = ByteBuffer.allocate(indexSectionSize);
        readFully(channel, buf, indexOffset);
        buf.flip();

        int count = buf.getInt();
        if (count < 0) {
            throw new IOException("Corrupted SSTable sparse index count: " + count);
        }
        List<SparseIndexEntry> entries = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            int keyLen = buf.getInt();
            byte[] keyBytes = new byte[keyLen];
            buf.get(keyBytes);
            long dataOffset = buf.getLong();
            entries.add(new SparseIndexEntry(new String(keyBytes, StandardCharsets.UTF_8), dataOffset));
        }
        return entries;
    }

    private static void readFully(FileChannel channel, ByteBuffer buf, long position) throws IOException {
        long pos = position;
        while (buf.hasRemaining()) {
            int read = channel.read(buf, pos);
            if (read < 0) {
                throw new EOFException("Unexpected EOF reading SSTable at offset " + pos);
            }
            pos += read;
        }
    }

    private record SparseIndexEntry(String key, long offset) {
    }

    private record RawEntry(SstableEntry entry, long nextOffset) {
    }
}
