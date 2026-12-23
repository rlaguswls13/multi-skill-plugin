package com.msp.ds.bloomskip;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;
import java.util.Objects;

/**
 * Pure Java 21 columnar/SSTable-style Bloom filter block-skipping index.
 */
public final class BloomBlockSkipIndex {

    private static final class BlockFilter {
        final String blockId;
        final BitSet bits;
        final int numBits;
        final int numHashes;

        BlockFilter(String blockId, int numBits, int numHashes) {
            this.blockId = blockId;
            this.numBits = numBits;
            this.numHashes = numHashes;
            this.bits = new BitSet(numBits);
        }

        void add(String key) {
            int h1 = fnv1a32(key);
            int h2 = mix32(h1 ^ 0x9E3779B9);
            for (int i = 0; i < numHashes; i++) {
                int idx = Math.floorMod(h1 + i * h2, numBits);
                bits.set(idx);
            }
        }

        boolean mightContain(String key) {
            int h1 = fnv1a32(key);
            int h2 = mix32(h1 ^ 0x9E3779B9);
            for (int i = 0; i < numHashes; i++) {
                int idx = Math.floorMod(h1 + i * h2, numBits);
                if (!bits.get(idx)) return false;
            }
            return true;
        }
    }

    private final int bitsPerBlock;
    private final int numHashes;
    private final List<BlockFilter> blocks = new ArrayList<>();

    public BloomBlockSkipIndex(int bitsPerBlock, int numHashes) {
        if (bitsPerBlock < 8 || numHashes < 1) {
            throw new IllegalArgumentException("bitsPerBlock >= 8 and numHashes >= 1 required");
        }
        this.bitsPerBlock = bitsPerBlock;
        this.numHashes = numHashes;
    }

    public BloomBlockSkipIndex indexBlock(String blockId, List<String> keys) {
        Objects.requireNonNull(blockId, "blockId must not be null");
        Objects.requireNonNull(keys, "keys must not be null");
        BlockFilter bf = new BlockFilter(blockId, bitsPerBlock, numHashes);
        for (String k : keys) {
            bf.add(k);
        }
        blocks.add(bf);
        return this;
    }

    public List<String> candidateBlocks(String key) {
        Objects.requireNonNull(key, "key must not be null");
        List<String> out = new ArrayList<>();
        for (BlockFilter bf : blocks) {
            if (bf.mightContain(key)) {
                out.add(bf.blockId);
            }
        }
        return List.copyOf(out);
    }

    private static int fnv1a32(String s) {
        int h = 0x811c9dc5;
        for (byte b : s.getBytes(StandardCharsets.UTF_8)) {
            h ^= (b & 0xff);
            h *= 0x01000193;
        }
        return h;
    }

    private static int mix32(int x) {
        x ^= (x >>> 16);
        x *= 0x7feb352d;
        x ^= (x >>> 15);
        x *= 0x846ca68b;
        x ^= (x >>> 16);
        return x;
    }
}
