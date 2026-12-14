package com.msp.prob.hllhybrid;

import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;

/**
 * Hybrid Sparse-to-Dense 64-bit HyperLogLog cardinality estimator (Pure Java 21).
 * Starts in exact SPARSE mode for small sets and automatically promotes to DENSE registers.
 */
public final class HybridHyperLogLog {

    public enum Mode { SPARSE, DENSE }

    private final int precision;
    private final int m;
    private final int sparseThreshold;
    private Mode mode = Mode.SPARSE;
    private Set<Long> sparseSet = new HashSet<>();
    private byte[] registers;

    public HybridHyperLogLog(int precision) {
        if (precision < 4 || precision > 16) {
            throw new IllegalArgumentException("precision must be between 4 and 16");
        }
        this.precision = precision;
        this.m = 1 << precision;
        this.sparseThreshold = Math.max(16, m / 4);
    }

    public void add(String item) {
        Objects.requireNonNull(item, "item");
        long hash = hash64(item.getBytes(StandardCharsets.UTF_8));
        addHash(hash);
    }

    private void addHash(long hash) {
        if (mode == Mode.SPARSE) {
            sparseSet.add(hash);
            if (sparseSet.size() > sparseThreshold) {
                promoteToDense();
            }
            return;
        }
        updateRegister(hash);
    }

    private void promoteToDense() {
        registers = new byte[m];
        for (long h : sparseSet) {
            updateRegister(h);
        }
        sparseSet = null;
        mode = Mode.DENSE;
    }

    private void updateRegister(long hash) {
        int idx = (int) (hash >>> (64 - precision));
        long remaining = (hash << precision) | (1L << (precision - 1));
        int rho = Long.numberOfLeadingZeros(remaining) + 1;
        if (rho > (registers[idx] & 0xFF)) {
            registers[idx] = (byte) rho;
        }
    }

    public Mode mode() {
        return mode;
    }

    public double estimate() {
        if (mode == Mode.SPARSE) {
            return sparseSet.size();
        }
        double alpha = switch (m) {
            case 16 -> 0.673;
            case 32 -> 0.697;
            case 64 -> 0.709;
            default -> 0.7213 / (1.0 + 1.079 / m);
        };
        double sum = 0.0;
        int zeros = 0;
        for (byte r : registers) {
            int v = r & 0xFF;
            sum += Math.scalb(1.0, -v);
            if (v == 0) zeros++;
        }
        double raw = alpha * m * m / sum;
        if (raw <= 2.5 * m && zeros > 0) {
            return m * Math.log((double) m / zeros);
        }
        return raw;
    }

    public HybridHyperLogLog merge(HybridHyperLogLog other) {
        Objects.requireNonNull(other, "other");
        if (this.precision != other.precision) {
            throw new IllegalArgumentException("Precision mismatch");
        }
        HybridHyperLogLog out = new HybridHyperLogLog(precision);
        if (this.mode == Mode.SPARSE && other.mode == Mode.SPARSE) {
            for (long h : this.sparseSet) out.addHash(h);
            for (long h : other.sparseSet) out.addHash(h);
            return out;
        }
        out.promoteToDense();
        copyIntoDense(this, out);
        copyIntoDense(other, out);
        return out;
    }

    private static void copyIntoDense(HybridHyperLogLog src, HybridHyperLogLog dst) {
        if (src.mode == Mode.SPARSE) {
            for (long h : src.sparseSet) dst.updateRegister(h);
        } else {
            for (int i = 0; i < dst.m; i++) {
                if ((src.registers[i] & 0xFF) > (dst.registers[i] & 0xFF)) {
                    dst.registers[i] = src.registers[i];
                }
            }
        }
    }

    private static long hash64(byte[] bytes) {
        long h = 0xcbf29ce484222325L;
        for (byte b : bytes) {
            h ^= (b & 0xFFL);
            h *= 0x100000001b3L;
        }
        h ^= (h >>> 30);
        h *= 0xbf58476d1ce4e5b9L;
        h ^= (h >>> 27);
        h *= 0x94d049bb133111ebL;
        h ^= (h >>> 31);
        return h;
    }
}
