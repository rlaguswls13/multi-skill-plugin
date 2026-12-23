package com.msp.ds.slabarena;

import java.nio.ByteBuffer;
import java.util.Objects;

/**
 * Pure Java 21 fixed-capacity bump-pointer byte slab arena allocator with zero GC churn on reset.
 */
public final class ByteSlabArenaAllocator {

    public record Slice(byte[] backing, int offset, int length) {
        public ByteBuffer asByteBuffer() {
            return ByteBuffer.wrap(backing, offset, length);
        }
    }

    private final byte[] slab;
    private int cursor = 0;

    public ByteSlabArenaAllocator(int capacityBytes) {
        if (capacityBytes <= 0) {
            throw new IllegalArgumentException("capacityBytes must be > 0");
        }
        this.slab = new byte[capacityBytes];
    }

    public Slice allocate(int size) {
        if (size < 0) {
            throw new IllegalArgumentException("size must be >= 0");
        }
        if (cursor + size > slab.length) {
            throw new IllegalStateException("Arena exhausted: requested=" + size + ", remaining=" + remainingBytes());
        }
        int offset = cursor;
        cursor += size;
        return new Slice(slab, offset, size);
    }

    public Slice copyOf(byte[] data) {
        Objects.requireNonNull(data, "data must not be null");
        Slice s = allocate(data.length);
        System.arraycopy(data, 0, slab, s.offset(), data.length);
        return s;
    }

    public int usedBytes() {
        return cursor;
    }

    public int remainingBytes() {
        return slab.length - cursor;
    }

    public void reset() {
        cursor = 0;
    }
}
