package com.msp.sys.binpatch;

import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Lightweight rolling-chunk binary delta patch generator and applier (COPY / INSERT operations).
 */
public final class BinaryDeltaPatchEngine {

    public sealed interface PatchOp permits CopyOp, InsertOp {
    }

    public record CopyOp(int sourceOffset, int length) implements PatchOp {
    }

    public record InsertOp(byte[] data) implements PatchOp {
    }

    public record BinaryPatch(int targetLength, List<PatchOp> operations) {
    }

    private static final int BLOCK_SIZE = 16;

    private BinaryDeltaPatchEngine() {
    }

    public static BinaryPatch diff(byte[] source, byte[] target) {
        Objects.requireNonNull(source, "source must not be null");
        Objects.requireNonNull(target, "target must not be null");

        Map<Integer, List<Integer>> index = new HashMap<>();
        for (int i = 0; i + BLOCK_SIZE <= source.length; i += BLOCK_SIZE) {
            int hash = blockHash(source, i);
            index.computeIfAbsent(hash, k -> new ArrayList<>()).add(i);
        }

        List<PatchOp> ops = new ArrayList<>();
        ByteArrayOutputStream pendingInsert = new ByteArrayOutputStream();
        int pos = 0;

        while (pos < target.length) {
            int matchOffset = -1;
            int matchLen = 0;
            if (pos + BLOCK_SIZE <= target.length) {
                int h = blockHash(target, pos);
                List<Integer> candidates = index.get(h);
                if (candidates != null) {
                    for (int cand : candidates) {
                        int len = commonPrefix(source, cand, target, pos);
                        if (len >= BLOCK_SIZE && len > matchLen) {
                            matchLen = len;
                            matchOffset = cand;
                        }
                    }
                }
            }
            if (matchOffset >= 0) {
                if (pendingInsert.size() > 0) {
                    ops.add(new InsertOp(pendingInsert.toByteArray()));
                    pendingInsert.reset();
                }
                ops.add(new CopyOp(matchOffset, matchLen));
                pos += matchLen;
            } else {
                pendingInsert.write(target[pos++]);
            }
        }
        if (pendingInsert.size() > 0) {
            ops.add(new InsertOp(pendingInsert.toByteArray()));
        }
        return new BinaryPatch(target.length, List.copyOf(ops));
    }

    public static byte[] apply(byte[] source, BinaryPatch patch) {
        Objects.requireNonNull(source, "source must not be null");
        Objects.requireNonNull(patch, "patch must not be null");
        ByteArrayOutputStream out = new ByteArrayOutputStream(patch.targetLength());
        for (PatchOp op : patch.operations()) {
            if (op instanceof CopyOp c) {
                if (c.sourceOffset() < 0 || c.sourceOffset() + c.length() > source.length) {
                    throw new IllegalArgumentException("CopyOp out of source bounds");
                }
                out.write(source, c.sourceOffset(), c.length());
            } else if (op instanceof InsertOp ins) {
                out.writeBytes(ins.data());
            }
        }
        byte[] result = out.toByteArray();
        if (result.length != patch.targetLength()) {
            throw new IllegalStateException("Patched length mismatch");
        }
        return result;
    }

    private static int blockHash(byte[] data, int off) {
        int h = 1;
        for (int i = 0; i < BLOCK_SIZE; i++) {
            h = 31 * h + data[off + i];
        }
        return h;
    }

    private static int commonPrefix(byte[] a, int aOff, byte[] b, int bOff) {
        int max = Math.min(a.length - aOff, b.length - bOff);
        int len = 0;
        while (len < max && a[aOff + len] == b[bOff + len]) len++;
        return len;
    }
}
