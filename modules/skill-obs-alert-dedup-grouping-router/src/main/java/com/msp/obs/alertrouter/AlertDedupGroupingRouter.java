package com.msp.obs.alertrouter;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;

/**
 * Deduplicates incoming alerts by canonical label fingerprint and groups unique alerts
 * by configured {@code groupBy} label keys (Alertmanager-style routing).
 */
public final class AlertDedupGroupingRouter {

    public record AlertEvent(String alertName, String severity, Map<String, String> labels, String summary) {
        public AlertEvent {
            Objects.requireNonNull(alertName, "alertName");
            Objects.requireNonNull(severity, "severity");
            labels = Map.copyOf(Objects.requireNonNull(labels, "labels"));
            summary = summary == null ? "" : summary;
        }

        public String fingerprint() {
            StringBuilder sb = new StringBuilder(alertName).append('|').append(severity);
            new TreeMap<>(labels).forEach((k, v) -> sb.append('|').append(k).append('=').append(v));
            return sb.toString();
        }
    }

    private final List<String> groupByLabels;

    public AlertDedupGroupingRouter(List<String> groupByLabels) {
        this.groupByLabels = List.copyOf(Objects.requireNonNull(groupByLabels, "groupByLabels"));
    }

    public Map<String, List<AlertEvent>> deduplicateAndGroup(List<AlertEvent> events) {
        Objects.requireNonNull(events, "events");
        Map<String, AlertEvent> unique = new LinkedHashMap<>();
        for (AlertEvent e : events) {
            unique.putIfAbsent(e.fingerprint(), e);
        }
        Map<String, List<AlertEvent>> grouped = new LinkedHashMap<>();
        for (AlertEvent e : unique.values()) {
            String groupKey = computeGroupKey(e);
            grouped.computeIfAbsent(groupKey, k -> new ArrayList<>()).add(e);
        }
        return grouped;
    }

    private String computeGroupKey(AlertEvent e) {
        if (groupByLabels.isEmpty()) return "default";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < groupByLabels.size(); i++) {
            if (i > 0) sb.append(',');
            String key = groupByLabels.get(i);
            sb.append(key).append('=').append(e.labels().getOrDefault(key, "*"));
        }
        return sb.toString();
    }
}
