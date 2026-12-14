package com.msp.msg.statechart;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Hierarchical Finite State Machine (Statechart) where child states inherit event transitions
 * from their parent states unless explicitly overridden.
 */
public final class HierarchicalStatechart {

    private final Map<String, String> parentOf = new HashMap<>();
    private final Map<String, Map<String, String>> transitions = new HashMap<>();
    private String currentState;

    public HierarchicalStatechart(String initialState) {
        this.currentState = Objects.requireNonNull(initialState, "initialState");
    }

    public HierarchicalStatechart defineState(String state, String parentState) {
        Objects.requireNonNull(state, "state");
        if (parentState != null) parentOf.put(state, parentState);
        return this;
    }

    public HierarchicalStatechart addTransition(String fromState, String event, String toState) {
        Objects.requireNonNull(fromState, "fromState");
        Objects.requireNonNull(event, "event");
        Objects.requireNonNull(toState, "toState");
        transitions.computeIfAbsent(fromState, k -> new HashMap<>()).put(event, toState);
        return this;
    }

    public synchronized boolean trigger(String event) {
        Objects.requireNonNull(event, "event");
        String cursor = currentState;
        while (cursor != null) {
            Map<String, String> map = transitions.get(cursor);
            if (map != null && map.containsKey(event)) {
                currentState = map.get(event);
                return true;
            }
            cursor = parentOf.get(cursor);
        }
        return false;
    }

    public synchronized String currentState() { return currentState; }

    public synchronized boolean isInState(String state) {
        String cursor = currentState;
        while (cursor != null) {
            if (cursor.equals(state)) return true;
            cursor = parentOf.get(cursor);
        }
        return false;
    }
}
