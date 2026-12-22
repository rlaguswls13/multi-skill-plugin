package com.msp.msg.auditdiff;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.BiConsumer;

/**
 * Replays an ordered domain event stream up to any two target versions and computes
 * a field-level audit diff between the two point-in-time aggregate states.
 */
public final class EventSourcingAuditDiff {

    public record DomainEvent(long version, String type, Map<String, Object> payload) {
        public DomainEvent {
            Objects.requireNonNull(type, "type cannot be null");
            payload = payload == null ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(payload));
        }
    }

    public record StateFieldDiff(String field, Object fromValue, Object toValue) {}

    public record AuditDiffResult(
            long fromVersion,
            long toVersion,
            Map<String, Object> fromState,
            Map<String, Object> toState,
            List<StateFieldDiff> changes) {}

    private EventSourcingAuditDiff() {}

    public static Map<String, Object> replayUpTo(
            List<DomainEvent> events, long targetVersion, BiConsumer<Map<String, Object>, DomainEvent> reducer) {
        Objects.requireNonNull(events, "events cannot be null");
        Objects.requireNonNull(reducer, "reducer cannot be null");
        Map<String, Object> state = new LinkedHashMap<>();
        for (DomainEvent ev : events) {
            if (ev.version() <= targetVersion) {
                reducer.accept(state, ev);
            }
        }
        return Collections.unmodifiableMap(state);
    }

    public static AuditDiffResult diffBetweenVersions(
            List<DomainEvent> events, long fromVersion, long toVersion,
            BiConsumer<Map<String, Object>, DomainEvent> reducer) {
        Map<String, Object> fromState = replayUpTo(events, fromVersion, reducer);
        Map<String, Object> toState = replayUpTo(events, toVersion, reducer);

        Set<String> allKeys = new LinkedHashSet<>();
        allKeys.addAll(fromState.keySet());
        allKeys.addAll(toState.keySet());

        List<StateFieldDiff> changes = new ArrayList<>();
        for (String k : allKeys) {
            Object a = fromState.get(k);
            Object b = toState.get(k);
            if (!Objects.equals(a, b)) {
                changes.add(new StateFieldDiff(k, a, b));
            }
        }
        return new AuditDiffResult(fromVersion, toVersion, fromState, toState, List.copyOf(changes));
    }
}
