package com.msp.msg.commandbus;

import java.time.Duration;
import java.util.Objects;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * Factory methods for standard CQRS command bus middlewares (validation, logging, timing, error handling).
 */
public final class CommandMiddlewares {

    private CommandMiddlewares() {
    }

    /**
     * Validates commands of {@code commandType} with {@code validator}, throwing
     * {@link CommandValidationException} before invoking downstream middlewares or handlers.
     */
    public static <C extends Command<?>> CommandMiddleware validation(
            Class<C> commandType,
            Predicate<C> validator,
            String errorMessage
    ) {
        Objects.requireNonNull(commandType, "commandType must not be null");
        Objects.requireNonNull(validator, "validator must not be null");
        Objects.requireNonNull(errorMessage, "errorMessage must not be null");

        return new CommandMiddleware() {
            @Override
            public <R> R intercept(Command<R> command, CommandExecution<R> next) {
                if (commandType.isInstance(command) && !validator.test(commandType.cast(command))) {
                    throw new CommandValidationException(errorMessage);
                }
                return next.proceed();
            }
        };
    }

    /**
     * Logs command dispatch start, completion, and failure events to {@code logSink}.
     */
    public static CommandMiddleware logging(Consumer<String> logSink) {
        Objects.requireNonNull(logSink, "logSink must not be null");
        return new CommandMiddleware() {
            @Override
            public <R> R intercept(Command<R> command, CommandExecution<R> next) {
                String name = command.getClass().getSimpleName();
                logSink.accept("START " + name);
                try {
                    R result = next.proceed();
                    logSink.accept("SUCCESS " + name);
                    return result;
                } catch (Throwable t) {
                    logSink.accept("FAILED " + name + ": " + t.getMessage());
                    throw t;
                }
            }
        };
    }

    /**
     * Measures command execution duration and reports it to {@code timingConsumer}.
     */
    public static CommandMiddleware timing(BiConsumer<Class<?>, Duration> timingConsumer) {
        Objects.requireNonNull(timingConsumer, "timingConsumer must not be null");
        return new CommandMiddleware() {
            @Override
            public <R> R intercept(Command<R> command, CommandExecution<R> next) {
                long startNanos = System.nanoTime();
                try {
                    return next.proceed();
                } finally {
                    Duration elapsed = Duration.ofNanos(Math.max(0L, System.nanoTime() - startNanos));
                    timingConsumer.accept(command.getClass(), elapsed);
                }
            }
        };
    }

    /**
     * Observes any exception thrown during command execution via {@code errorConsumer} and rethrows it.
     */
    public static CommandMiddleware errorHandling(BiConsumer<Command<?>, Throwable> errorConsumer) {
        Objects.requireNonNull(errorConsumer, "errorConsumer must not be null");
        return new CommandMiddleware() {
            @Override
            public <R> R intercept(Command<R> command, CommandExecution<R> next) {
                try {
                    return next.proceed();
                } catch (Throwable t) {
                    errorConsumer.accept(command, t);
                    throw t;
                }
            }
        };
    }
}
