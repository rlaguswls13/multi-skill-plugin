package com.msp.conc.vactor;

/**
 * Supervision decision returned when an actor throws an exception while processing a message.
 */
public enum SupervisionDirective {
    /** Log/handle the error and continue processing subsequent mailbox messages. */
    RESUME,
    /** Stop the actor immediately and fail any remaining pending ask futures. */
    STOP
}
