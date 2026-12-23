package com.msp.msg.dlqsummary;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * Pure Java 21 dead-letter queue (DLQ) alert summarizer grouping failures by topic and error class.
 */
public final class DeadLetterAlertSummarizer {

    public record DlqItem(String topic, String errorType, String message) {
        public DlqItem {
            Objects.requireNonNull(topic, "topic must not be null");
            Objects.requireNonNull(errorType, "errorType must not be null");
            message = message == null ? "" : message;
        }
    }

    public record DlqGroup(String topic, String errorType, long count, String sampleMessage) {
    }

    public record Summary(long totalItems, List<DlqGroup> topGroups) {
        public String toMarkdown() {
            StringBuilder sb = new StringBuilder();
            sb.append("DLQ Summary (total=").append(totalItems).append(")\n");
            for (DlqGroup g : topGroups) {
                sb.append("- `").append(g.topic()).append("` / `").append(g.errorType())
                        .append("`: ").append(g.count()).append(" (e.g. ").append(g.sampleMessage()).append(")\n");
            }
            return sb.toString();
        }
    }

    private DeadLetterAlertSummarizer() {
    }

    public static Summary summarize(List<DlqItem> items, int maxGroups) {
        Objects.requireNonNull(items, "items must not be null");
        Map<String, List<DlqItem>> grouped = items.stream()
                .collect(Collectors.groupingBy(i -> i.topic() + "\0" + i.errorType()));
        List<DlqGroup> groups = grouped.values().stream()
                .map(list -> new DlqGroup(list.get(0).topic(), list.get(0).errorType(),
                        list.size(), list.get(0).message()))
                .sorted(Comparator.comparingLong(DlqGroup::count).reversed()
                        .thenComparing(DlqGroup::topic))
                .limit(Math.max(0, maxGroups))
                .toList();
        return new Summary(items.size(), groups);
    }
}
