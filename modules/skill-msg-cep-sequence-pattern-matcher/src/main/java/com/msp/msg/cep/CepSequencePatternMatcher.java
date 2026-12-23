package com.msp.msg.cep;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Complex Event Processing (CEP) temporal sequence pattern matcher supporting A -> !C -> B detection.
 */
public final class CepSequencePatternMatcher {

    public record Event(String key, String type, Instant timestamp) {
    }

    public record PatternMatch(String key, Event startEvent, Event endEvent) {
    }

    private final String startType;
    private final String endType;
    private final String forbiddenBetweenType;
    private final Duration maxWindow;
    private final Map<String, List<Event>> openStarts = new HashMap<>();

    public CepSequencePatternMatcher(String startType, String endType, String forbiddenBetweenType, Duration maxWindow) {
        this.startType = Objects.requireNonNull(startType, "startType must not be null");
        this.endType = Objects.requireNonNull(endType, "endType must not be null");
        this.forbiddenBetweenType = forbiddenBetweenType;
        this.maxWindow = Objects.requireNonNull(maxWindow, "maxWindow must not be null");
    }

    public synchronized Optional<PatternMatch> process(Event event) {
        Objects.requireNonNull(event, "event must not be null");
        List<Event> starts = openStarts.computeIfAbsent(event.key(), k -> new ArrayList<>());
        // Prune expired partial matches
        starts.removeIf(s -> Duration.between(s.timestamp(), event.timestamp()).minus(maxWindow).isPositive());

        if (forbiddenBetweenType != null && forbiddenBetweenType.equals(event.type())) {
            starts.clear();
            return Optional.empty();
        }
        if (endType.equals(event.type()) && !starts.isEmpty()) {
            Event matchedStart = starts.remove(0);
            return Optional.of(new PatternMatch(event.key(), matchedStart, event));
        }
        if (startType.equals(event.type())) {
            starts.add(event);
        }
        return Optional.empty();
    }
}
