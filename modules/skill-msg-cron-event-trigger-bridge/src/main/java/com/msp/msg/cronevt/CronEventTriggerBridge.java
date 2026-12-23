package com.msp.msg.cronevt;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * Deterministic periodic cron-slot to event bridge that prevents double firing for identical schedule slots.
 */
public final class CronEventTriggerBridge {

    public record ScheduleRule(String eventType, long intervalSeconds, String payload) {
        public ScheduleRule {
            Objects.requireNonNull(eventType, "eventType must not be null");
            Objects.requireNonNull(payload, "payload must not be null");
            if (intervalSeconds <= 0) {
                throw new IllegalArgumentException("intervalSeconds must be > 0");
            }
        }
    }

    public record TriggeredEvent(String eventType, long slotEpochSecond, Instant firedAt, String payload) {
    }

    private final List<ScheduleRule> rules = new ArrayList<>();
    private final List<Long> lastSlot = new ArrayList<>();

    public synchronized CronEventTriggerBridge register(ScheduleRule rule) {
        Objects.requireNonNull(rule, "rule must not be null");
        rules.add(rule);
        lastSlot.add(Long.MIN_VALUE);
        return this;
    }

    public synchronized List<TriggeredEvent> tick(Instant now, Consumer<TriggeredEvent> sink) {
        Objects.requireNonNull(now, "now must not be null");
        Objects.requireNonNull(sink, "sink must not be null");
        long epoch = now.getEpochSecond();
        List<TriggeredEvent> fired = new ArrayList<>();
        for (int i = 0; i < rules.size(); i++) {
            ScheduleRule r = rules.get(i);
            long slot = Math.floorDiv(epoch, r.intervalSeconds()) * r.intervalSeconds();
            if (slot > lastSlot.get(i)) {
                lastSlot.set(i, slot);
                TriggeredEvent ev = new TriggeredEvent(r.eventType(), slot, now, r.payload());
                fired.add(ev);
                sink.accept(ev);
            }
        }
        return List.copyOf(fired);
    }
}
