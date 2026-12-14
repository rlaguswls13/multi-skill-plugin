package com.msp.msg.procmanager;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BiFunction;

/**
 * Correlation-keyed Process Manager (EIP) that routes domain events to stateful long-running
 * process instances and collects emitted follow-up commands.
 */
public final class ProcessManagerEngine<S, E, C> {

    public record TransitionResult<S, C>(S newState, List<C> commands, boolean completed) {
        public TransitionResult {
            Objects.requireNonNull(newState, "newState");
            commands = List.copyOf(Objects.requireNonNull(commands, "commands"));
        }
    }

    private final BiFunction<S, E, TransitionResult<S, C>> handler;
    private final Map<String, S> activeStates = new LinkedHashMap<>();
    private final Map<String, S> completedStates = new LinkedHashMap<>();

    public ProcessManagerEngine(BiFunction<S, E, TransitionResult<S, C>> handler) {
        this.handler = Objects.requireNonNull(handler, "handler");
    }

    public synchronized void start(String correlationId, S initialState) {
        Objects.requireNonNull(correlationId, "correlationId");
        Objects.requireNonNull(initialState, "initialState");
        activeStates.put(correlationId, initialState);
    }

    public synchronized List<C> handleEvent(String correlationId, E event) {
        Objects.requireNonNull(correlationId, "correlationId");
        Objects.requireNonNull(event, "event");
        S current = activeStates.get(correlationId);
        if (current == null) {
            throw new IllegalStateException("No active process for correlationId: " + correlationId);
        }
        TransitionResult<S, C> res = handler.apply(current, event);
        if (res.completed()) {
            activeStates.remove(correlationId);
            completedStates.put(correlationId, res.newState());
        } else {
            activeStates.put(correlationId, res.newState());
        }
        return new ArrayList<>(res.commands());
    }

    public synchronized Optional<S> activeState(String correlationId) {
        return Optional.ofNullable(activeStates.get(correlationId));
    }

    public synchronized Optional<S> completedState(String correlationId) {
        return Optional.ofNullable(completedStates.get(correlationId));
    }
}
