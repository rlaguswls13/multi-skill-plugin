package com.msp.msg.upcaster;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Function;

/**
 * Immutable sequential domain event upcaster pipeline.
 *
 * <p>Chains versioned {@link EventUpcaster} steps (e.g., {@code v1 -> v2 -> v3}), supporting:
 * <ul>
 *   <li>1-to-1 payload/schema evolution</li>
 *   <li>1-to-N event splitting (each emitted event continues upcasting if further upcasters match)</li>
 *   <li>1-to-0 event dropping (deprecated event removal)</li>
 *   <li>Cross-type renaming migrations</li>
 *   <li>Build-time duplicate, cycle, and schema version gap validation</li>
 * </ul>
 */
public final class EventUpcasterChain {

    private static final int MAX_STEPS_PER_EVENT = 1_000;

    private record Key(String eventType, int version) {}

    private final Map<Key, EventUpcaster> upcasters;

    private EventUpcasterChain(Map<Key, EventUpcaster> upcasters) {
        this.upcasters = Collections.unmodifiableMap(new LinkedHashMap<>(upcasters));
    }

    public static Builder builder() {
        return new Builder();
    }

    /**
     * Upcasts a single event through all matching upcaster steps until no further upcaster applies.
     */
    public List<VersionedEvent> upcast(VersionedEvent event) {
        Objects.requireNonNull(event, "event must not be null");
        List<VersionedEvent> terminal = new ArrayList<>();
        Deque<VersionedEvent> stack = new ArrayDeque<>();
        stack.push(event);

        int steps = 0;
        while (!stack.isEmpty()) {
            VersionedEvent current = stack.pop();
            Key key = new Key(current.eventType(), current.schemaVersion());
            EventUpcaster upcaster = upcasters.get(key);
            if (upcaster == null) {
                terminal.add(current);
                continue;
            }
            if (++steps > MAX_STEPS_PER_EVENT) {
                throw new UpcasterChainException(
                        "Exceeded maximum upcast steps (" + MAX_STEPS_PER_EVENT + ") for event: " + key);
            }
            List<VersionedEvent> nextEvents = upcaster.upcast(current);
            // Push in reverse order so left-to-right output ordering is preserved
            for (int i = nextEvents.size() - 1; i >= 0; i--) {
                stack.push(nextEvents.get(i));
            }
        }
        return List.copyOf(terminal);
    }

    /**
     * Upcasts an ordered list of events, preserving relative order across 1-to-1, 1-to-N, and 1-to-0 transformations.
     */
    public List<VersionedEvent> upcastAll(List<VersionedEvent> events) {
        Objects.requireNonNull(events, "events must not be null");
        List<VersionedEvent> result = new ArrayList<>();
        for (VersionedEvent event : events) {
            result.addAll(upcast(event));
        }
        return List.copyOf(result);
    }

    /**
     * Upcasts an event up to a specific {@code targetVersion} of the same event type.
     * Throws {@link UpcasterChainException} if {@code targetVersion} is lower than current version
     * or unreachable due to a version gap.
     */
    public List<VersionedEvent> upcastTo(VersionedEvent event, int targetVersion) {
        Objects.requireNonNull(event, "event must not be null");
        if (targetVersion < event.schemaVersion()) {
            throw new UpcasterChainException(
                    "Cannot downgrade event " + event.eventType() + " from v" + event.schemaVersion()
                            + " to v" + targetVersion);
        }
        if (event.schemaVersion() == targetVersion) {
            return List.of(event);
        }

        List<VersionedEvent> terminal = new ArrayList<>();
        Deque<VersionedEvent> stack = new ArrayDeque<>();
        stack.push(event);

        int steps = 0;
        while (!stack.isEmpty()) {
            VersionedEvent current = stack.pop();
            if (current.schemaVersion() == targetVersion) {
                terminal.add(current);
                continue;
            }
            if (current.schemaVersion() > targetVersion) {
                throw new UpcasterChainException(
                        "Upcaster overshot targetVersion v" + targetVersion + " for " + current.eventType()
                                + " (reached v" + current.schemaVersion() + ")");
            }
            Key key = new Key(current.eventType(), current.schemaVersion());
            EventUpcaster upcaster = upcasters.get(key);
            if (upcaster == null) {
                throw new UpcasterChainException(
                        "Version gap detected: no upcaster registered for " + current.eventType()
                                + " v" + current.schemaVersion() + " to reach v" + targetVersion);
            }
            if (++steps > MAX_STEPS_PER_EVENT) {
                throw new UpcasterChainException(
                        "Exceeded maximum upcast steps (" + MAX_STEPS_PER_EVENT + ") for event: " + key);
            }
            List<VersionedEvent> nextEvents = upcaster.upcast(current);
            for (int i = nextEvents.size() - 1; i >= 0; i--) {
                stack.push(nextEvents.get(i));
            }
        }
        return List.copyOf(terminal);
    }

    /**
     * Returns the highest registered target version for the given eventType, or {@code 1} if none registered.
     */
    public int latestVersion(String eventType) {
        if (eventType == null || eventType.isBlank()) {
            throw new IllegalArgumentException("eventType must not be blank");
        }
        int max = 1;
        for (EventUpcaster upcaster : upcasters.values()) {
            if (upcaster.targetEventType().equals(eventType)) {
                max = Math.max(max, upcaster.toVersion());
            }
            if (upcaster.sourceEventType().equals(eventType)) {
                max = Math.max(max, upcaster.fromVersion());
            }
        }
        return max;
    }

    public int size() {
        return upcasters.size();
    }

    public static final class Builder {

        private final Map<Key, EventUpcaster> entries = new LinkedHashMap<>();
        private boolean validateContiguousGaps = true;

        private Builder() {
        }

        public Builder register(EventUpcaster upcaster) {
            Objects.requireNonNull(upcaster, "upcaster must not be null");
            if (upcaster.sourceEventType().equals(upcaster.targetEventType())
                    && upcaster.toVersion() <= upcaster.fromVersion()) {
                throw new UpcasterChainException(
                        "Same-type upcaster must advance version strictly: "
                                + upcaster.sourceEventType() + " v" + upcaster.fromVersion()
                                + " -> v" + upcaster.toVersion());
            }
            Key key = new Key(upcaster.sourceEventType(), upcaster.fromVersion());
            if (entries.containsKey(key)) {
                throw new UpcasterChainException(
                        "Duplicate upcaster registration for " + key.eventType() + " v" + key.version());
            }
            entries.put(key, upcaster);
            return this;
        }

        public Builder registerOneToOne(
                String eventType,
                int fromVersion,
                int toVersion,
                Function<VersionedEvent, VersionedEvent> transformer
        ) {
            return register(EventUpcaster.oneToOne(eventType, fromVersion, toVersion, transformer));
        }

        public Builder registerOneToMany(
                String eventType,
                int fromVersion,
                int toVersion,
                Function<VersionedEvent, List<VersionedEvent>> splitter
        ) {
            return register(EventUpcaster.oneToMany(eventType, fromVersion, toVersion, splitter));
        }

        public Builder registerDrop(String eventType, int fromVersion, int toVersion) {
            return register(EventUpcaster.drop(eventType, fromVersion, toVersion));
        }

        public Builder validateContiguousGaps(boolean enabled) {
            this.validateContiguousGaps = enabled;
            return this;
        }

        public EventUpcasterChain build() {
            validateNoCycles();
            if (validateContiguousGaps) {
                validateNoVersionGaps();
            }
            return new EventUpcasterChain(entries);
        }

        private void validateNoCycles() {
            // 0 = unvisited, 1 = visiting, 2 = visited
            Map<Key, Integer> state = new HashMap<>();
            for (Key start : entries.keySet()) {
                if (state.getOrDefault(start, 0) != 0) {
                    continue;
                }
                Key curr = start;
                List<Key> path = new ArrayList<>();
                while (curr != null) {
                    int st = state.getOrDefault(curr, 0);
                    if (st == 1) {
                        throw new UpcasterChainException("Cycle detected in upcaster chain involving " + curr);
                    }
                    if (st == 2) {
                        break;
                    }
                    state.put(curr, 1);
                    path.add(curr);
                    EventUpcaster upcaster = entries.get(curr);
                    curr = upcaster == null ? null : new Key(upcaster.targetEventType(), upcaster.toVersion());
                }
                for (Key visited : path) {
                    state.put(visited, 2);
                }
            }
        }

        private void validateNoVersionGaps() {
            // Group same-type upcasters by eventType and ensure every intermediate version forms a single contiguous chain
            Map<String, List<EventUpcaster>> byType = new LinkedHashMap<>();
            for (EventUpcaster u : entries.values()) {
                if (u.sourceEventType().equals(u.targetEventType())) {
                    byType.computeIfAbsent(u.sourceEventType(), k -> new ArrayList<>()).add(u);
                }
            }
            for (Map.Entry<String, List<EventUpcaster>> entry : byType.entrySet()) {
                String type = entry.getKey();
                List<EventUpcaster> list = entry.getValue();
                if (list.size() <= 1) {
                    continue;
                }
                Set<Integer> fromVersions = new TreeSet<>();
                Map<Integer, Integer> transitions = new HashMap<>();
                int maxTo = 0;
                for (EventUpcaster u : list) {
                    fromVersions.add(u.fromVersion());
                    transitions.put(u.fromVersion(), u.toVersion());
                    maxTo = Math.max(maxTo, u.toVersion());
                }
                int start = fromVersions.iterator().next();
                int reached = start;
                int visitedCount = 0;
                while (transitions.containsKey(reached)) {
                    reached = transitions.get(reached);
                    visitedCount++;
                }
                if (visitedCount != list.size() || reached != maxTo) {
                    throw new UpcasterChainException(
                            "Schema version gap detected for eventType '" + type
                                    + "': chain starting at v" + start + " stopped at v" + reached
                                    + " (expected continuous chain to v" + maxTo + ")");
                }
            }
        }
    }
}
