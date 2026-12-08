package com.msp.msg.fsm;

/**
 * Result of firing an event on a {@link StateMachine}.
 */
public record TransitionResult<S, E>(
        boolean transitioned,
        S previousState,
        S currentState,
        E event,
        String reason
) {
}
