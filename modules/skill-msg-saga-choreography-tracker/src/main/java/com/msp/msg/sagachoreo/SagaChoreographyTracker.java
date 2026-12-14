package com.msp.msg.sagachoreo;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Tracks choreographed distributed Sagas by recording observed milestone events,
 * detecting completion, compensation/failure states, and SLA deadline timeouts.
 */
public final class SagaChoreographyTracker {

    public enum Status { IN_PROGRESS, COMPLETED, COMPENSATING, FAILED, TIMED_OUT }

    public record SagaInstance(
            String sagaId,
            Status status,
            Set<String> requiredEvents,
            Set<String> observedEvents,
            Instant deadline) {
        public SagaInstance {
            requiredEvents = Set.copyOf(requiredEvents);
            observedEvents = Set.copyOf(observedEvents);
        }
    }

    private final Map<String, MutableSaga> sagas = new LinkedHashMap<>();

    private static final class MutableSaga {
        final String sagaId;
        final Set<String> required;
        final Set<String> observed = new LinkedHashSet<>();
        final Instant deadline;
        Status status = Status.IN_PROGRESS;

        MutableSaga(String sagaId, Set<String> required, Instant deadline) {
            this.sagaId = sagaId;
            this.required = Set.copyOf(required);
            this.deadline = deadline;
        }

        SagaInstance snapshot() {
            return new SagaInstance(sagaId, status, required, observed, deadline);
        }
    }

    public synchronized SagaInstance start(String sagaId, List<String> requiredEvents, Instant deadline) {
        Objects.requireNonNull(sagaId, "sagaId");
        Objects.requireNonNull(requiredEvents, "requiredEvents");
        Objects.requireNonNull(deadline, "deadline");
        MutableSaga ms = new MutableSaga(sagaId, new LinkedHashSet<>(requiredEvents), deadline);
        sagas.put(sagaId, ms);
        return ms.snapshot();
    }

    public synchronized SagaInstance recordEvent(String sagaId, String eventName) {
        MutableSaga ms = require(sagaId);
        if (ms.status == Status.IN_PROGRESS) {
            ms.observed.add(eventName);
            if (ms.observed.containsAll(ms.required)) {
                ms.status = Status.COMPLETED;
            }
        }
        return ms.snapshot();
    }

    public synchronized SagaInstance markCompensating(String sagaId) {
        MutableSaga ms = require(sagaId);
        ms.status = Status.COMPENSATING;
        return ms.snapshot();
    }

    public synchronized SagaInstance markFailed(String sagaId) {
        MutableSaga ms = require(sagaId);
        ms.status = Status.FAILED;
        return ms.snapshot();
    }

    public synchronized List<SagaInstance> sweepTimeouts(Instant now) {
        Objects.requireNonNull(now, "now");
        List<SagaInstance> timedOut = new java.util.ArrayList<>();
        for (MutableSaga ms : sagas.values()) {
            if (ms.status == Status.IN_PROGRESS && now.isAfter(ms.deadline)) {
                ms.status = Status.TIMED_OUT;
                timedOut.add(ms.snapshot());
            }
        }
        return timedOut;
    }

    private MutableSaga require(String sagaId) {
        MutableSaga ms = sagas.get(sagaId);
        if (ms == null) throw new IllegalArgumentException("Unknown saga: " + sagaId);
        return ms;
    }
}
