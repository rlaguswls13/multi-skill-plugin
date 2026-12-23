package com.msp.sys.sparsezero;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

/**
 * Scans byte arrays for contiguous zero-byte holes, builds sparse extent maps, and restores exact bytes.
 */
public final class SparseZeroChunkScanner {

    public record DataExtent(int offset, byte[] data) {
    }

    public record SparseImage(int totalLength, List<DataExtent> extents, long zeroHoleBytes) {
        public double sparsityRatio() {
            return totalLength == 0 ? 0.0 : (double) zeroHoleBytes / totalLength;
        }
    }

    private SparseZeroChunkScanner() {
    }

    public static SparseImage scan(byte[] raw, int minHoleBytes) {
        Objects.requireNonNull(raw, "raw must not be null");
        if (minHoleBytes <= 0) throw new IllegalArgumentException("minHoleBytes must be > 0");
        List<DataExtent> extents = new ArrayList<>();
        int n = raw.length;
        int dataStart = -1;
        long holes = 0;

        int i = 0;
        while (i < n) {
            if (raw[i] == 0) {
                int zStart = i;
                while (i < n && raw[i] == 0) i++;
                int zLen = i - zStart;
                if (zLen >= minHoleBytes) {
                    if (dataStart >= 0) {
                        extents.add(new DataExtent(dataStart, Arrays.copyOfRange(raw, dataStart, zStart)));
                        dataStart = -1;
                    }
                    holes += zLen;
                } else if (dataStart < 0) {
                    dataStart = zStart;
                }
            } else {
                if (dataStart < 0) dataStart = i;
                i++;
            }
        }
        if (dataStart >= 0) {
            extents.add(new DataExtent(dataStart, Arrays.copyOfRange(raw, dataStart, n)));
        }
        return new SparseImage(n, List.copyOf(extents), holes);
    }

    public static byte[] materialize(SparseImage image) {
        Objects.requireNonNull(image, "image must not be null");
        byte[] out = new byte[image.totalLength()];
        for (DataExtent e : image.extents()) {
            System.arraycopy(e.data(), 0, out, e.offset(), e.data().length);
        }
        return out;
    }
}
