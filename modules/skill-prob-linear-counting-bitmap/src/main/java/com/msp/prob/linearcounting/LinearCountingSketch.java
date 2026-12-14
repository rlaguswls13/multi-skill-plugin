package com.msp.prob.linearcounting;

import java.nio.charset.StandardCharsets;
import java.util.BitSet;
import java.util.Objects;

/**
 * Bitmap-based Linear Counting cardinality estimator (-m * ln(V / m)) with bitwise OR merge (Pure Java 21).
 */
public final class LinearCountingSketch {

    private final int bitSize;
    private final BitSet bits;

    public LinearCountingSketch(int bitSize) {
        if (bitSize < 64) throw new IllegalArgumentException("bitSize must be >= 64");
        this.bitSize = bitSize;
        this.bits = new BitSet(bitSize);
    }

    public void add(String item) {
        Objects.requireNonNull(item, "item");
        int idx = Math.floorMod(hash32(item.getBytes(StandardCharsets.UTF_8)), bitSize);
        bits.set(idx);
    }

    public double estimate() {
        int setBits = bits.cardinality();
        if (setBits == 0) return 0.0;
        int emptyBits = bitSize - setBits;
        if (emptyBits == 0) {
            return -bitSize * Math.log(0.5 / bitSize);
        }
        return -bitSize * Math.log((double) emptyBits / bitSize);
    }

    public double loadFactor() {
        return (double) bits.cardinality() / bitSize;
    }

    public LinearCountingSketch merge(LinearCountingSketch other) {
        Objects.requireNonNull(other, "other");
        if (this.bitSize != other.bitSize) {
            throw new IllegalArgumentException("Cannot merge sketches of different bit sizes");
        }
        LinearCountingSketch out = new LinearCountingSketch(bitSize);
        out.bits.or(this.bits);
        out.bits.or(other.bits);
        return out;
    }

    public int bitSize() { return bitSize; }

    private static int hash32(byte[] data) {
        int h = 0x811c9dc5;
        for (byte b : data) {
            h ^= (b & 0xFF);
            h *= 0x01000193;
        }
        h ^= (h >>> 16);
        h *= 0x85ebca6b;
        h ^= (h >>> 13);
        h *= 0xc2b2ae35;
        h ^= (h >>> 16);
        return h;
    }
}
