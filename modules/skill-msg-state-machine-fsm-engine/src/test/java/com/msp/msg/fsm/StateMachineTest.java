package com.msp.msg.fsm;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class StateMachineTest {

    enum OrderState { CREATED, PAID, SHIPPED, DELIVERED, CANCELLED }
    enum OrderEvent { PAY, SHIP, DELIVER, CANCEL }

    record OrderCtx(int amount, boolean inventoryReserved) {
    }

    @Test
    void orderLifecycleHappyPathAndAuditLog() {
        Clock fixedClock = Clock.fixed(Instant.parse("2026-06-15T12:00:00Z"), ZoneOffset.UTC);
        StateMachine<OrderState, OrderEvent, OrderCtx> fsm = StateMachine.<OrderState, OrderEvent, OrderCtx>builder(OrderState.CREATED)
                .clock(fixedClock)
                .transition(OrderState.CREATED, OrderEvent.PAY, OrderState.PAID)
                .transition(OrderState.PAID, OrderEvent.SHIP, OrderState.SHIPPED)
                .transition(OrderState.SHIPPED, OrderEvent.DELIVER, OrderState.DELIVERED)
                .build();

        assertEquals(OrderState.CREATED, fsm.currentState());
        assertTrue(fsm.fire(OrderEvent.PAY).transitioned());
        assertTrue(fsm.fire(OrderEvent.SHIP).transitioned());
        TransitionResult<OrderState, OrderEvent> finalRes = fsm.fire(OrderEvent.DELIVER);

        assertTrue(finalRes.transitioned());
        assertEquals(OrderState.DELIVERED, fsm.currentState());
        assertEquals(3, fsm.auditLog().size());
        assertEquals(Instant.parse("2026-06-15T12:00:00Z"), fsm.auditLog().get(0).timestamp());
        assertTrue(fsm.auditLog().stream().allMatch(TransitionAudit::accepted));
    }

    @Test
    void guardPredicateRejectsThenAllowsTransition() {
        StateMachine<OrderState, OrderEvent, OrderCtx> fsm = StateMachine.<OrderState, OrderEvent, OrderCtx>builder(OrderState.CREATED)
                .transition(OrderState.CREATED, OrderEvent.PAY, OrderState.PAID,
                        ctx -> ctx != null && ctx.amount() > 0 && ctx.inventoryReserved(), null)
                .build();

        TransitionResult<OrderState, OrderEvent> rejected = fsm.fire(OrderEvent.PAY, new OrderCtx(1000, false));
        assertFalse(rejected.transitioned());
        assertEquals("GUARD_REJECTED", rejected.reason());
        assertEquals(OrderState.CREATED, fsm.currentState());

        TransitionResult<OrderState, OrderEvent> accepted = fsm.fire(OrderEvent.PAY, new OrderCtx(1000, true));
        assertTrue(accepted.transitioned());
        assertEquals(OrderState.PAID, fsm.currentState());

        assertEquals(2, fsm.auditLog().size());
        assertFalse(fsm.auditLog().get(0).accepted());
        assertEquals("GUARD_REJECTED", fsm.auditLog().get(0).reason());
        assertTrue(fsm.auditLog().get(1).accepted());
    }

    @Test
    void executesExitThenTransitionThenEntryActionsInOrder() {
        List<String> trace = new ArrayList<>();
        StateMachine<OrderState, OrderEvent, String> fsm = StateMachine.<OrderState, OrderEvent, String>builder(OrderState.CREATED)
                .onExit(OrderState.CREATED, ctx -> trace.add("exit:CREATED:" + ctx))
                .transition(OrderState.CREATED, OrderEvent.PAY, OrderState.PAID,
                        ctx -> true, ctx -> trace.add("action:PAY:" + ctx))
                .onEntry(OrderState.PAID, ctx -> trace.add("entry:PAID:" + ctx))
                .build();

        fsm.fire(OrderEvent.PAY, "ord-1");
        assertEquals(List.of("exit:CREATED:ord-1", "action:PAY:ord-1", "entry:PAID:ord-1"), trace);
    }

    @Test
    void multipleGuardedTransitionsOnSameEventSelectFirstMatching() {
        StateMachine<OrderState, OrderEvent, OrderCtx> fsm = StateMachine.<OrderState, OrderEvent, OrderCtx>builder(OrderState.CREATED)
                .transition(OrderState.CREATED, OrderEvent.PAY, OrderState.CANCELLED,
                        ctx -> ctx != null && ctx.amount() <= 0, null)
                .transition(OrderState.CREATED, OrderEvent.PAY, OrderState.PAID,
                        ctx -> ctx != null && ctx.amount() > 0, null)
                .build();

        TransitionResult<OrderState, OrderEvent> res = fsm.fire(OrderEvent.PAY, new OrderCtx(0, true));
        assertTrue(res.transitioned());
        assertEquals(OrderState.CANCELLED, fsm.currentState());
    }

    @Test
    void undefinedEventReturnsNoTransitionAndKeepsState() {
        StateMachine<OrderState, OrderEvent, OrderCtx> fsm = StateMachine.<OrderState, OrderEvent, OrderCtx>builder(OrderState.CREATED)
                .transition(OrderState.CREATED, OrderEvent.PAY, OrderState.PAID)
                .build();

        TransitionResult<OrderState, OrderEvent> res = fsm.fire(OrderEvent.DELIVER);
        assertFalse(res.transitioned());
        assertEquals("NO_TRANSITION", res.reason());
        assertEquals(OrderState.CREATED, fsm.currentState());
        assertEquals(1, fsm.auditLog().size());
        assertEquals("NO_TRANSITION", fsm.auditLog().get(0).reason());
    }

    @Test
    void canFireAndAllowedEventsReflectGuardsAndState() {
        StateMachine<OrderState, OrderEvent, OrderCtx> fsm = StateMachine.<OrderState, OrderEvent, OrderCtx>builder(OrderState.CREATED)
                .transition(OrderState.CREATED, OrderEvent.PAY, OrderState.PAID,
                        ctx -> ctx != null && ctx.amount() > 0, null)
                .transition(OrderState.CREATED, OrderEvent.CANCEL, OrderState.CANCELLED)
                .build();

        assertFalse(fsm.canFire(OrderEvent.PAY, new OrderCtx(0, true)));
        assertTrue(fsm.canFire(OrderEvent.CANCEL, new OrderCtx(0, true)));
        assertEquals(Set.of(OrderEvent.CANCEL), fsm.allowedEvents(new OrderCtx(0, true)));
        assertEquals(Set.of(OrderEvent.PAY, OrderEvent.CANCEL), fsm.allowedEvents(new OrderCtx(500, true)));
    }
}
