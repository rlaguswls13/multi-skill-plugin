package com.msp.obs.timeline;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * Chronologically sorts incident timeline events, computes MTTD (Mean Time To Detect) and
 * MTTR (Mean Time To Resolve), and renders a post-mortem Markdown timeline table.
 */
public final class IncidentTimelineBuilder {

    public enum Phase { STARTED, DETECTED, MITIGATED, RESOLVED, NOTE }

    public record TimelineEvent(Instant timestamp, Phase phase, String actor, String description) {
        public TimelineEvent {
            Objects.requireNonNull(timestamp, "timestamp");
            Objects.requireNonNull(phase, "phase");
            Objects.requireNonNull(actor, "actor");
            Objects.requireNonNull(description, "description");
        }
    }

    public record IncidentSummary(
            String incidentId,
            List<TimelineEvent> orderedEvents,
            Duration mttd,
            Duration mttr) {
        public IncidentSummary {
            orderedEvents = List.copyOf(orderedEvents);
        }

        public String toMarkdown() {
            StringBuilder sb = new StringBuilder("# Incident Timeline: ").append(incidentId).append("\n\n");
            if (mttd != null) sb.append("- **MTTD**: ").append(mttd).append('\n');
            if (mttr != null) sb.append("- **MTTR**: ").append(mttr).append('\n');
            sb.append("\n| Timestamp | Phase | Actor | Description |\n| --- | --- | --- | --- |\n");
            for (TimelineEvent e : orderedEvents) {
                sb.append("| ").append(e.timestamp()).append(" | ").append(e.phase())
                  .append(" | ").append(e.actor()).append(" | ").append(e.description()).append(" |\n");
            }
            return sb.toString();
        }
    }

    private final String incidentId;
    private final List<TimelineEvent> events = new ArrayList<>();

    public IncidentTimelineBuilder(String incidentId) {
        this.incidentId = Objects.requireNonNull(incidentId, "incidentId");
    }

    public IncidentTimelineBuilder add(Instant timestamp, Phase phase, String actor, String description) {
        events.add(new TimelineEvent(timestamp, phase, actor, description));
        return this;
    }

    public IncidentSummary build() {
        List<TimelineEvent> sorted = new ArrayList<>(events);
        sorted.sort(Comparator.comparing(TimelineEvent::timestamp));
        Instant started = firstTimestampOf(sorted, Phase.STARTED);
        Instant detected = firstTimestampOf(sorted, Phase.DETECTED);
        Instant resolved = firstTimestampOf(sorted, Phase.RESOLVED);
        Duration mttd = (started != null && detected != null) ? Duration.between(started, detected) : null;
        Duration mttr = (started != null && resolved != null) ? Duration.between(started, resolved) : null;
        return new IncidentSummary(incidentId, sorted, mttd, mttr);
    }

    private static Instant firstTimestampOf(List<TimelineEvent> sorted, Phase phase) {
        for (TimelineEvent e : sorted) {
            if (e.phase() == phase) return e.timestamp();
        }
        return null;
    }
}
