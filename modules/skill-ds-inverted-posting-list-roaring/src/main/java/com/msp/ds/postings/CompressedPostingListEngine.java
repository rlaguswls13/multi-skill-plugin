package com.msp.ds.postings;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

/**
 * Pure Java 21 delta-varint compressed sorted posting list engine supporting fast AND / OR set operations.
 */
public final class CompressedPostingListEngine {

    private CompressedPostingListEngine() {
    }

    public static byte[] encodeDeltaVarint(int[] sortedDocIds) {
        Objects.requireNonNull(sortedDocIds, "sortedDocIds must not be null");
        List<Byte> bytes = new ArrayList<>();
        int prev = 0;
        for (int i = 0; i < sortedDocIds.length; i++) {
            int doc = sortedDocIds[i];
            if (i > 0 && doc <= prev) {
                throw new IllegalArgumentException("Doc IDs must be strictly increasing");
            }
            int delta = i == 0 ? doc : doc - prev;
            prev = doc;
            writeVarint(bytes, delta);
        }
        byte[] out = new byte[bytes.size()];
        for (int i = 0; i < bytes.size(); i++) out[i] = bytes.get(i);
        return out;
    }

    public static int[] decodeDeltaVarint(byte[] encoded) {
        Objects.requireNonNull(encoded, "encoded must not be null");
        List<Integer> docs = new ArrayList<>();
        int idx = 0;
        int prev = 0;
        while (idx < encoded.length) {
            int shift = 0;
            int val = 0;
            while (true) {
                int b = encoded[idx++] & 0xff;
                val |= (b & 0x7f) << shift;
                if ((b & 0x80) == 0) break;
                shift += 7;
            }
            int doc = docs.isEmpty() ? val : prev + val;
            docs.add(doc);
            prev = doc;
        }
        return docs.stream().mapToInt(Integer::intValue).toArray();
    }

    public static int[] intersect(int[] a, int[] b) {
        int i = 0, j = 0, k = 0;
        int[] buf = new int[Math.min(a.length, b.length)];
        while (i < a.length && j < b.length) {
            if (a[i] == b[j]) {
                buf[k++] = a[i];
                i++;
                j++;
            } else if (a[i] < b[j]) {
                i++;
            } else {
                j++;
            }
        }
        return Arrays.copyOf(buf, k);
    }

    public static int[] union(int[] a, int[] b) {
        int i = 0, j = 0, k = 0;
        int[] buf = new int[a.length + b.length];
        while (i < a.length && j < b.length) {
            if (a[i] == b[j]) {
                buf[k++] = a[i++];
                j++;
            } else if (a[i] < b[j]) {
                buf[k++] = a[i++];
            } else {
                buf[k++] = b[j++];
            }
        }
        while (i < a.length) buf[k++] = a[i++];
        while (j < b.length) buf[k++] = b[j++];
        return Arrays.copyOf(buf, k);
    }

    private static void writeVarint(List<Byte> out, int value) {
        int v = value;
        while ((v & ~0x7f) != 0) {
            out.add((byte) ((v & 0x7f) | 0x80));
            v >>>= 7;
        }
        out.add((byte) v);
    }
}
