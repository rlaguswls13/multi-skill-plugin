package com.msp.msg.commandbus;

/**
 * Handler responsible for executing a single typed {@link Command}.
 *
 * @param <C> command type
 * @param <R> result type
 */
@FunctionalInterface
public interface CommandHandler<C extends Command<R>, R> {
    R handle(C command);
}
