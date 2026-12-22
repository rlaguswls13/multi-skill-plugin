package com.msp.obs.configdrift;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Compares baseline vs current runtime configuration snapshots to detect configuration drift
 * ({@code ADDED}, {@code REMOVED}, {@code MODIFIED}) with automatic masking of sensitive keys.
 */
public final class ConfigDriftDetector {

    public enum ChangeType { ADDED, REMOVED, MODIFIED }

    public record DriftEntry(String key, ChangeType type, String baselineValue, String currentValue, boolean masked) {}

    public record DriftReport(List<DriftEntry> entries) {
        public boolean hasDrift() {
            return !entries.isEmpty();
        }
    }

    private static final List<String> DEFAULT_SENSITIVE_MARKERS = List.of("password", "secret", "token", "apikey", "api_key", "private");

    private ConfigDriftDetector() {}

    public static DriftReport detect(Map<String, String> baseline, Map<String, String> current) {
        return detect(baseline, current, Set.of());
    }

    public static DriftReport detect(Map<String, String> baseline, Map<String, String> current, Set<String> ignoredKeys) {
        Objects.requireNonNull(baseline, "baseline cannot be null");
        Objects.requireNonNull(current, "current cannot be null");
        Set<String> ignored = ignoredKeys == null ? Set.of() : ignoredKeys;

        Set<String> allKeys = new LinkedHashSet<>();
        allKeys.addAll(baseline.keySet());
        allKeys.addAll(current.keySet());

        List<DriftEntry> entries = new ArrayList<>();
        for (String key : allKeys) {
            if (ignored.contains(key)) continue;
            boolean inBase = baseline.containsKey(key);
            boolean inCur = current.containsKey(key);
            boolean sensitive = isSensitiveKey(key);
            if (!inBase && inCur) {
                entries.add(new DriftEntry(key, ChangeType.ADDED, null, mask(current.get(key), sensitive), sensitive));
            } else if (inBase && !inCur) {
                entries.add(new DriftEntry(key, ChangeType.REMOVED, mask(baseline.get(key), sensitive), null, sensitive));
            } else if (!Objects.equals(baseline.get(key), current.get(key))) {
                entries.add(new DriftEntry(key, ChangeType.MODIFIED,
                        mask(baseline.get(key), sensitive), mask(current.get(key), sensitive), sensitive));
            }
        }
        return new DriftReport(List.copyOf(entries));
    }

    private static boolean isSensitiveKey(String key) {
        String lower = key.toLowerCase(Locale.ROOT);
        for (String marker : DEFAULT_SENSITIVE_MARKERS) {
            if (lower.contains(marker)) return true;
        }
        return false;
    }

    private static String mask(String val, boolean sensitive) {
        return (sensitive && val != null) ? "***" : val;
    }
}
