package com.msp.msg.commandbus;

/**
 * Marker interface for a CQRS command expecting a response of type {@code R}.
 *
 * @param <R> result type returned by the command handler
 */
public interface Command<R> {
}
