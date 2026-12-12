package com.msp.msg.commandbus;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class CommandBusTest {

    record CreateOrder(String orderId, int amount) implements Command<String> {}
    record CancelOrder(String orderId) implements Command<Boolean> {}

    @Test
    void dispatchRoutesTypedCommandsToRegisteredHandlers() {
        CommandBus bus = new CommandBus()
                .register(CreateOrder.class, cmd -> "CREATED:" + cmd.orderId() + ":" + cmd.amount())
                .register(CancelOrder.class, cmd -> cmd.orderId().startsWith("ORD-"));

        assertTrue(bus.isRegistered(CreateOrder.class));
        assertEquals("CREATED:ORD-1:500", bus.dispatch(new CreateOrder("ORD-1", 500)));
        assertTrue(bus.dispatch(new CancelOrder("ORD-1")));
        assertFalse(bus.dispatch(new CancelOrder("TMP-1")));
    }

    @Test
    void middlewarePipelineExecutesInOnionOrder() {
        List<String> trace = new ArrayList<>();
        CommandBus bus = new CommandBus()
                .use(new CommandMiddleware() {
                    @Override
                    public <R> R intercept(Command<R> command, CommandExecution<R> next) {
                        trace.add("M1-before");
                        R res = next.proceed();
                        trace.add("M1-after");
                        return res;
                    }
                })
                .use(new CommandMiddleware() {
                    @Override
                    public <R> R intercept(Command<R> command, CommandExecution<R> next) {
                        trace.add("M2-before");
                        R res = next.proceed();
                        trace.add("M2-after");
                        return res;
                    }
                })
                .register(CreateOrder.class, cmd -> {
                    trace.add("handler");
                    return cmd.orderId();
                });

        assertEquals("ORD-9", bus.dispatch(new CreateOrder("ORD-9", 100)));
        assertEquals(List.of("M1-before", "M2-before", "handler", "M2-after", "M1-after"), trace);
    }

    @Test
    void validationMiddlewareShortCircuitsInvalidCommands() {
        AtomicBoolean handlerCalled = new AtomicBoolean(false);
        CommandBus bus = new CommandBus()
                .use(CommandMiddlewares.validation(
                        CreateOrder.class,
                        cmd -> cmd.amount() > 0,
                        "Order amount must be positive"))
                .register(CreateOrder.class, cmd -> {
                    handlerCalled.set(true);
                    return "OK";
                });

        CommandValidationException ex = assertThrows(CommandValidationException.class, () ->
                bus.dispatch(new CreateOrder("ORD-2", 0))
        );
        assertEquals("Order amount must be positive", ex.getMessage());
        assertFalse(handlerCalled.get());

        assertEquals("OK", bus.dispatch(new CreateOrder("ORD-2", 100)));
        assertTrue(handlerCalled.get());
    }

    @Test
    void loggingAndTimingMiddlewaresRecordExecutionDetails() {
        List<String> logs = new ArrayList<>();
        AtomicReference<Class<?>> timedType = new AtomicReference<>();
        AtomicReference<Duration> timedDuration = new AtomicReference<>();

        CommandBus bus = new CommandBus()
                .use(CommandMiddlewares.logging(logs::add))
                .use(CommandMiddlewares.timing((type, dur) -> {
                    timedType.set(type);
                    timedDuration.set(dur);
                }))
                .register(CreateOrder.class, cmd -> "DONE");

        assertEquals("DONE", bus.dispatch(new CreateOrder("ORD-3", 250)));
        assertEquals(List.of("START CreateOrder", "SUCCESS CreateOrder"), logs);
        assertEquals(CreateOrder.class, timedType.get());
        assertNotNull(timedDuration.get());
        assertFalse(timedDuration.get().isNegative());
    }

    @Test
    void errorHandlingMiddlewareCapturesAndRethrowsExceptions() {
        List<String> errors = new ArrayList<>();
        List<String> logs = new ArrayList<>();
        CommandBus bus = new CommandBus()
                .use(CommandMiddlewares.errorHandling((cmd, err) ->
                        errors.add(cmd.getClass().getSimpleName() + ":" + err.getMessage())))
                .use(CommandMiddlewares.logging(logs::add))
                .register(CancelOrder.class, cmd -> {
                    throw new IllegalStateException("Already shipped");
                });

        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                bus.dispatch(new CancelOrder("ORD-4"))
        );
        assertEquals("Already shipped", ex.getMessage());
        assertEquals(List.of("CancelOrder:Already shipped"), errors);
        assertEquals(List.of("START CancelOrder", "FAILED CancelOrder: Already shipped"), logs);
    }

    @Test
    void unregisteredDuplicateAndNullArgumentsThrowExceptions() {
        CommandBus bus = new CommandBus()
                .register(CreateOrder.class, cmd -> "OK");

        assertThrows(CommandHandlerNotFoundException.class, () -> bus.dispatch(new CancelOrder("ORD-5")));
        assertThrows(IllegalStateException.class, () -> bus.register(CreateOrder.class, cmd -> "DUP"));
        assertThrows(NullPointerException.class, () -> bus.dispatch(null));
        assertThrows(NullPointerException.class, () -> bus.use(null));
        assertThrows(NullPointerException.class, () -> bus.register(null, cmd -> "X"));
    }
}
