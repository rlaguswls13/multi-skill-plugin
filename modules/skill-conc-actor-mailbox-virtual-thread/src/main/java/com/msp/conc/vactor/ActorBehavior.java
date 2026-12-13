package com.msp.conc.vactor;

/**
 * Sequential message handler executed on the actor's dedicated Virtual Thread.
 *
 * @param <M> message type
 */
@FunctionalInterface
public interface ActorBehavior<M> {

    /**
     * Processes one message and optionally returns a reply value (used by {@code ask}).
     */
    Object onMessage(M message) throws Exception;
}
