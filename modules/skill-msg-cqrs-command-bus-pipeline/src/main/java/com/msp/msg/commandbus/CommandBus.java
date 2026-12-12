package com.msp.msg.commandbus;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Thread-safe typed CQRS Command Bus with composable onion-style middleware pipeline.
 */
public final class CommandBus {

    private final ConcurrentHashMap<Class<?>, CommandHandler<?, ?>> handlers = new ConcurrentHashMap<>();
    private final CopyOnWriteArrayList<CommandMiddleware> middlewares = new CopyOnWriteArrayList<>();

    /**
     * Registers a single handler for {@code commandType}.
     *
     * @throws IllegalStateException if a handler is already registered for {@code commandType}
     */
    public <C extends Command<R>, R> CommandBus register(Class<C> commandType, CommandHandler<C, R> handler) {
        Objects.requireNonNull(commandType, "commandType must not be null");
        Objects.requireNonNull(handler, "handler must not be null");
        if (handlers.putIfAbsent(commandType, handler) != null) {
            throw new IllegalStateException("CommandHandler already registered for: " + commandType.getName());
        }
        return this;
    }

    /**
     * Appends a middleware to the pipeline. Middlewares execute in registration order
     * (first registered is outermost).
     */
    public CommandBus use(CommandMiddleware middleware) {
        Objects.requireNonNull(middleware, "middleware must not be null");
        middlewares.add(middleware);
        return this;
    }

    public boolean isRegistered(Class<?> commandType) {
        Objects.requireNonNull(commandType, "commandType must not be null");
        return handlers.containsKey(commandType);
    }

    /**
     * Dispatches {@code command} through all registered middlewares to its typed handler.
     *
     * @throws CommandHandlerNotFoundException if no handler is registered for {@code command.getClass()}
     */
    @SuppressWarnings("unchecked")
    public <C extends Command<R>, R> R dispatch(C command) {
        Objects.requireNonNull(command, "command must not be null");
        CommandHandler<C, R> handler = (CommandHandler<C, R>) handlers.get(command.getClass());
        if (handler == null) {
            throw new CommandHandlerNotFoundException(command.getClass());
        }

        CommandExecution<R> chain = () -> handler.handle(command);
        List<CommandMiddleware> snapshot = List.copyOf(middlewares);
        for (int i = snapshot.size() - 1; i >= 0; i--) {
            CommandMiddleware mw = snapshot.get(i);
            CommandExecution<R> next = chain;
            chain = () -> mw.intercept(command, next);
        }
        return chain.proceed();
    }
}
