package com.msp.starter.eventmsg;

import com.msp.msg.cloudevents.CloudEvent;
import com.msp.msg.dagworkflow.DagWorkflow;
import com.msp.msg.dagworkflow.WorkflowContext;
import com.msp.msg.dagworkflow.WorkflowResults.TaskStatus;
import com.msp.msg.dagworkflow.WorkflowResults.WorkflowResult;
import com.msp.msg.fsm.StateMachine;
import com.msp.msg.idempotentconsumer.IdempotentConsumerStore;
import com.msp.msg.topicrouter.TopicWildcardRouter;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class EventMessagingKitTest {

    enum PaymentState { PENDING, AUTHORIZED, SETTLED, FAILED }
    enum PaymentEvent { AUTHORIZE, SETTLE, FAIL }

    @Test
    void cloudEventJsonAndBinaryHeadersViaFacade() {
        CloudEvent event = EventMessagingKit.cloudEventBuilder()
                .id("ce-101")
                .source("/billing/checkout")
                .type("com.msp.payment.authorized")
                .datacontenttype("application/json")
                .subject("inv-500")
                .time(Instant.parse("2026-06-15T09:00:00Z"))
                .extension("tenant", "korea")
                .data("{\"invoiceId\":\"inv-500\",\"amount\":49000}")
                .build();

        String json = EventMessagingKit.toCloudEventJson(event);
        assertEquals(event, EventMessagingKit.fromCloudEventJson(json));

        Map<String, String> headers = EventMessagingKit.toCloudEventHeaders(event);
        assertEquals("ce-101", headers.get("ce-id"));
        assertEquals("korea", headers.get("ce-tenant"));
        assertEquals(event, EventMessagingKit.fromCloudEventHeaders(headers, event.data()));
    }

    @Test
    void topicWildcardRouterDispatchViaFacade() {
        assertTrue(EventMessagingKit.matchesTopic("orders.*.created", "orders.kr.created"));
        assertTrue(EventMessagingKit.matchesTopic("orders.#", "orders.kr.vip.created"));

        TopicWildcardRouter<String> router = EventMessagingKit.newTopicRouter();
        List<String> hits = new ArrayList<>();
        router.subscribe("orders.#", m -> hits.add("audit:" + m.payload()));
        router.subscribe("orders.*.paid", m -> hits.add("fulfill:" + m.payload()));

        int count = router.publish("orders.kr.paid", "ORD-77");
        assertEquals(2, count);
        assertEquals(List.of("audit:ORD-77", "fulfill:ORD-77"), hits);
    }

    @Test
    void stateMachineTransitionsAndGuardsViaFacade() {
        StateMachine<PaymentState, PaymentEvent, Integer> fsm = EventMessagingKit
                .<PaymentState, PaymentEvent, Integer>stateMachineBuilder(PaymentState.PENDING)
                .transition(PaymentState.PENDING, PaymentEvent.AUTHORIZE, PaymentState.AUTHORIZED,
                        amount -> amount != null && amount > 0, null)
                .transition(PaymentState.AUTHORIZED, PaymentEvent.SETTLE, PaymentState.SETTLED)
                .build();

        assertFalse(fsm.fire(PaymentEvent.AUTHORIZE, 0).transitioned());
        assertTrue(fsm.fire(PaymentEvent.AUTHORIZE, 25000).transitioned());
        assertTrue(fsm.fire(PaymentEvent.SETTLE, 25000).transitioned());
        assertEquals(PaymentState.SETTLED, fsm.currentState());
        assertEquals(3, fsm.auditLog().size());
    }

    @Test
    void dagWorkflowParallelExecutionViaFacade() {
        DagWorkflow wf = EventMessagingKit.dagWorkflowBuilder()
                .task("loadCart", ctx -> 10000)
                .task("discount", ctx -> ctx.get("loadCart", Integer.class) - 1000, "loadCart")
                .task("loyaltyPoints", ctx -> ctx.get("loadCart", Integer.class) / 100, "loadCart")
                .task("summary", ctx -> "pay=" + ctx.get("discount", Integer.class)
                        + ",pts=" + ctx.get("loyaltyPoints", Integer.class), "discount", "loyaltyPoints")
                .build();

        WorkflowContext ctx = EventMessagingKit.newWorkflowContext();
        WorkflowResult result = wf.execute(ctx);

        assertTrue(result.success());
        assertEquals("pay=9000,pts=100", result.taskResults().get("summary").output());
        assertEquals(TaskStatus.SUCCEEDED, result.taskResults().get("summary").status());
    }

    @Test
    void idempotentConsumerStoreViaFacade() {
        Clock fixed = Clock.fixed(Instant.parse("2026-06-15T10:00:00Z"), ZoneOffset.UTC);
        IdempotentConsumerStore store = EventMessagingKit.newIdempotentStore(Duration.ofMinutes(10), fixed);
        List<String> processed = new ArrayList<>();

        assertTrue(store.tryProcess("evt-1", () -> processed.add("evt-1")));
        assertFalse(store.tryProcess("evt-1", () -> processed.add("evt-1")));
        assertEquals(1, processed.size());
        assertEquals(1, store.metrics().duplicateCount());
    }

    @Test
    void endToEndEventDrivenOrderPipelineCombiningAllFiveSkills() {
        IdempotentConsumerStore dedup = EventMessagingKit.newIdempotentStore(Duration.ofMinutes(5));
        StateMachine<PaymentState, PaymentEvent, String> fsm = EventMessagingKit
                .<PaymentState, PaymentEvent, String>stateMachineBuilder(PaymentState.PENDING)
                .transition(PaymentState.PENDING, PaymentEvent.AUTHORIZE, PaymentState.AUTHORIZED)
                .transition(PaymentState.AUTHORIZED, PaymentEvent.SETTLE, PaymentState.SETTLED)
                .build();

        DagWorkflow settlementDag = EventMessagingKit.dagWorkflowBuilder()
                .task("reserveLedger", ctx -> "LEDGER-OK")
                .task("notifyCustomer", ctx -> "EMAIL-SENT", "reserveLedger")
                .task("updateReadModel", ctx -> "CQRS-UPDATED", "reserveLedger")
                .build();

        TopicWildcardRouter<CloudEvent> bus = EventMessagingKit.newTopicRouter();
        List<WorkflowResult> dagOutcomes = new ArrayList<>();

        bus.subscribe("payments.*.authorized", msg -> {
            CloudEvent ce = msg.payload();
            dedup.tryProcess(ce.id(), () -> {
                if (fsm.fire(PaymentEvent.AUTHORIZE, ce.subject()).transitioned()) {
                    WorkflowResult wfRes = settlementDag.execute();
                    dagOutcomes.add(wfRes);
                    if (wfRes.success()) {
                        fsm.fire(PaymentEvent.SETTLE, ce.subject());
                    }
                }
            });
        });

        CloudEvent wireEvent = EventMessagingKit.cloudEventBuilder()
                .id("evt-order-999")
                .source("/gateway/pg")
                .type("com.msp.payments.authorized")
                .datacontenttype("application/json")
                .subject("ORD-999")
                .data("{\"orderId\":\"ORD-999\"}")
                .build();

        // Serialize -> Deserialize over JSON wire format, then deliver twice (simulating at-least-once broker)
        CloudEvent received1 = EventMessagingKit.fromCloudEventJson(EventMessagingKit.toCloudEventJson(wireEvent));
        CloudEvent received2 = EventMessagingKit.fromCloudEventJson(EventMessagingKit.toCloudEventJson(wireEvent));

        bus.publish("payments.kr.authorized", received1);
        bus.publish("payments.kr.authorized", received2); // duplicate delivery

        assertEquals(PaymentState.SETTLED, fsm.currentState());
        assertEquals(1, dagOutcomes.size());
        assertTrue(dagOutcomes.get(0).success());
        assertEquals(1, dedup.metrics().processedCount());
        assertEquals(1, dedup.metrics().duplicateCount());
    }
}
