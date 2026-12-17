package com.msp.val.kanon;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Pure Java k-Anonymity generalizer &amp; equivalence-class checker.
 * Generalizes quasi-identifiers (numeric bucketing, prefix masking) and verifies/suppresses
 * equivalence classes smaller than {@code k}.
 */
public final class KAnonymityGeneralizer {

    private KAnonymityGeneralizer() {
    }

    public static String bucketNumeric(int value, int bucketSize) {
        if (bucketSize <= 0) throw new IllegalArgumentException("bucketSize must be > 0");
        int low = Math.floorDiv(value, bucketSize) * bucketSize;
        int high = low + bucketSize - 1;
        return low + "-" + high;
    }

    public static String maskSuffix(String value, int keepPrefixLen) {
        if (value == null) return "*";
        if (keepPrefixLen <= 0) return "*".repeat(value.length());
        if (value.length() <= keepPrefixLen) return value;
        return value.substring(0, keepPrefixLen) + "*".repeat(value.length() - keepPrefixLen);
    }

    public static boolean satisfiesKAnonymity(List<Map<String, String>> records, List<String> quasiIdentifiers, int k) {
        if (k <= 0) throw new IllegalArgumentException("k must be > 0");
        Objects.requireNonNull(records, "records");
        Objects.requireNonNull(quasiIdentifiers, "quasiIdentifiers");
        if (records.isEmpty()) return true;
        Map<List<String>, Integer> counts = countClasses(records, quasiIdentifiers);
        for (int c : counts.values()) {
            if (c < k) return false;
        }
        return true;
    }

    /** Suppresses (drops) records belonging to equivalence classes with size &lt; k. */
    public static List<Map<String, String>> suppressUnderK(
            List<Map<String, String>> records, List<String> quasiIdentifiers, int k) {
        if (k <= 0) throw new IllegalArgumentException("k must be > 0");
        Map<List<String>, Integer> counts = countClasses(records, quasiIdentifiers);
        List<Map<String, String>> kept = new ArrayList<>();
        for (Map<String, String> r : records) {
            if (counts.get(keyOf(r, quasiIdentifiers)) >= k) {
                kept.add(Map.copyOf(r));
            }
        }
        return List.copyOf(kept);
    }

    private static Map<List<String>, Integer> countClasses(List<Map<String, String>> records, List<String> qis) {
        Map<List<String>, Integer> counts = new LinkedHashMap<>();
        for (Map<String, String> r : records) {
            counts.merge(keyOf(r, qis), 1, Integer::sum);
        }
        return counts;
    }

    private static List<String> keyOf(Map<String, String> record, List<String> qis) {
        List<String> key = new ArrayList<>(qis.size());
        for (String qi : qis) {
            key.add(record.getOrDefault(qi, ""));
        }
        return key;
    }
}
