package com.msp.msg.commandbus;

/**
 * Continuation representing the remaining middleware chain and terminal command handler.
 *
 * @param <R> result type
 */
@FunctionalInterface
public interface CommandExecution<R> {
    R proceed();
}
