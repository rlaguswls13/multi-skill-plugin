package com.msp.msg.fsm;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * Thread-safe declarative Finite State Machine (FSM) engine.
 *
 * <p>Supports typed states {@code S}, typed events {@code E}, optional transition context {@code C},
 * guard predicates, {@code onExit}/{@code onEntry}/transition actions, and a complete transition audit log.</p>
 */
public final class StateMachine<S, E, C> {

    private record TransitionDef<S, E, C>(
            S from,
            E event,
            S to,
            Predicate<C> guard,
            Consumer<C> action
    ) {
    }

    private S currentState;
    private final Map<S, List<TransitionDef<S, E, C>>> transitionsByState;
    private final Map<S, List<Consumer<C>>> entryActions;
    private final Map<S, List<Consumer<C>>> exitActions;
    private final Clock clock;
    private final List<TransitionAudit<S, E>> auditLog = new ArrayList<>();

    private StateMachine(
            S initialState,
            Map<S, List<TransitionDef<S, E, C>>> transitionsByState,
            Map<S, List<Consumer<C>>> entryActions,
            Map<S, List<Consumer<C>>> exitActions,
            Clock clock
    ) {
        this.currentState = Objects.requireNonNull(initialState, "initialState must not be null");
        this.transitionsByState = transitionsByState;
        this.entryActions = entryActions;
        this.exitActions = exitActions;
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
    }

    public static <S, E, C> Builder<S, E, C> builder(S initialState) {
        return new Builder<>(initialState);
    }

    public synchronized S currentState() {
        return currentState;
    }

    public synchronized boolean canFire(E event, C context) {
        Objects.requireNonNull(event, "event must not be null");
        List<TransitionDef<S, E, C>> defs = transitionsByState.getOrDefault(currentState, List.of());
        for (TransitionDef<S, E, C> def : defs) {
            if (def.event().equals(event) && def.guard().test(context)) {
                return true;
            }
        }
        return false;
    }

    public synchronized Set<E> allowedEvents(C context) {
        Set<E> allowed = new LinkedHashSet<>();
        List<TransitionDef<S, E, C>> defs = transitionsByState.getOrDefault(currentState, List.of());
        for (TransitionDef<S, E, C> def : defs) {
            if (def.guard().test(context)) {
                allowed.add(def.event());
            }
        }
        return Collections.unmodifiableSet(allowed);
    }

    public TransitionResult<S, E> fire(E event) {
        return fire(event, null);
    }

    /**
     * Attempts to transition the state machine on the given {@code event} and {@code context}.
     *
     * <p>Execution order when accepted:
     * <ol>
     *   <li>{@code onExit} actions for previous state</li>
     *   <li>transition action</li>
     *   <li>state update to target state</li>
     *   <li>{@code onEntry} actions for target state</li>
     *   <li>append audit entry</li>
     * </ol>
     */
    public synchronized TransitionResult<S, E> fire(E event, C context) {
        Objects.requireNonNull(event, "event must not be null");
        S from = this.currentState;
        Instant now = clock.instant();

        List<TransitionDef<S, E, C>> defs = transitionsByState.getOrDefault(from, List.of());
        boolean eventDefinedForState = false;
        TransitionDef<S, E, C> matched = null;

        for (TransitionDef<S, E, C> def : defs) {
            if (def.event().equals(event)) {
                eventDefinedForState = true;
                if (def.guard().test(context)) {
                    matched = def;
                    break;
                }
            }
        }

        if (matched == null) {
            String reason = eventDefinedForState ? "GUARD_REJECTED" : "NO_TRANSITION";
            auditLog.add(new TransitionAudit<>(from, event, from, now, false, reason));
            return new TransitionResult<>(false, from, from, event, reason);
        }

        S to = matched.to();
        for (Consumer<C> exit : exitActions.getOrDefault(from, List.of())) {
            exit.accept(context);
        }
        if (matched.action() != null) {
            matched.action().accept(context);
        }
        this.currentState = to;
        for (Consumer<C> entry : entryActions.getOrDefault(to, List.of())) {
            entry.accept(context);
        }

        auditLog.add(new TransitionAudit<>(from, event, to, now, true, "OK"));
        return new TransitionResult<>(true, from, to, event, "OK");
    }

    public synchronized List<TransitionAudit<S, E>> auditLog() {
        return List.copyOf(auditLog);
    }

    public static final class Builder<S, E, C> {
        private final S initialState;
        private final Map<S, List<TransitionDef<S, E, C>>> transitions = new LinkedHashMap<>();
        private final Map<S, List<Consumer<C>>> entryActions = new LinkedHashMap<>();
        private final Map<S, List<Consumer<C>>> exitActions = new LinkedHashMap<>();
        private Clock clock = Clock.systemUTC();

        private Builder(S initialState) {
            this.initialState = Objects.requireNonNull(initialState, "initialState must not be null");
        }

        public Builder<S, E, C> transition(S from, E event, S to) {
            return transition(from, event, to, ctx -> true, null);
        }

        public Builder<S, E, C> transition(S from, E event, S to, Predicate<C> guard, Consumer<C> action) {
            Objects.requireNonNull(from, "from state must not be null");
            Objects.requireNonNull(event, "event must not be null");
            Objects.requireNonNull(to, "to state must not be null");
            Predicate<C> effectiveGuard = guard != null ? guard : ctx -> true;
            transitions.computeIfAbsent(from, k -> new ArrayList<>())
                    .add(new TransitionDef<>(from, event, to, effectiveGuard, action));
            return this;
        }

        public Builder<S, E, C> onEntry(S state, Consumer<C> action) {
            Objects.requireNonNull(state, "state must not be null");
            Objects.requireNonNull(action, "action must not be null");
            entryActions.computeIfAbsent(state, k -> new ArrayList<>()).add(action);
            return this;
        }

        public Builder<S, E, C> onExit(S state, Consumer<C> action) {
            Objects.requireNonNull(state, "state must not be null");
            Objects.requireNonNull(action, "action must not be null");
            exitActions.computeIfAbsent(state, k -> new ArrayList<>()).add(action);
            return this;
        }

        public Builder<S, E, C> clock(Clock clock) {
            this.clock = Objects.requireNonNull(clock, "clock must not be null");
            return this;
        }

        public StateMachine<S, E, C> build() {
            Map<S, List<TransitionDef<S, E, C>>> frozenTransitions = new LinkedHashMap<>();
            transitions.forEach((k, v) -> frozenTransitions.put(k, List.copyOf(v)));
            Map<S, List<Consumer<C>>> frozenEntries = new LinkedHashMap<>();
            entryActions.forEach((k, v) -> frozenEntries.put(k, List.copyOf(v)));
            Map<S, List<Consumer<C>>> frozenExits = new LinkedHashMap<>();
            exitActions.forEach((k, v) -> frozenExits.put(k, List.copyOf(v)));
            return new StateMachine<>(initialState, frozenTransitions, frozenEntries, frozenExits, clock);
        }
    }
}
