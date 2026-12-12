package com.msp.msg.commandbus;

/**
 * Composable middleware interceptor executed around command handling.
 */
@FunctionalInterface
public interface CommandMiddleware {
    <R> R intercept(Command<R> command, CommandExecution<R> next);
}
