package com.msp.starter.eventmsg;

import com.msp.msg.cloudevents.CloudEvent;
import com.msp.msg.commandbus.Command;
import com.msp.msg.commandbus.CommandBus;
import com.msp.msg.commandbus.CommandMiddlewares;
import com.msp.msg.commandbus.CommandValidationException;
import com.msp.msg.dagworkflow.DagWorkflow;
import com.msp.msg.dagworkflow.WorkflowContext;
import com.msp.msg.dagworkflow.WorkflowResults.TaskStatus;
import com.msp.msg.dagworkflow.WorkflowResults.WorkflowResult;
import com.msp.msg.eventstore.AppendOnlyEventStore;
import com.msp.msg.eventstore.EventData;
import com.msp.msg.eventstore.OptimisticConcurrencyException;
import com.msp.msg.fsm.StateMachine;
import com.msp.msg.idempotentconsumer.IdempotentConsumerStore;
import com.msp.msg.projection.EventSource;
import com.msp.msg.projection.ProjectionCheckpointRunner;
import com.msp.msg.projection.ProjectionRunResult;
import com.msp.msg.querybus.CacheableQueryBus;
import com.msp.msg.querybus.Query;
import com.msp.msg.snapshot.AggregateSnapshotManager;
import com.msp.msg.topicrouter.TopicWildcardRouter;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class EventMessagingKitTest {

    enum PaymentState { PENDING, AUTHORIZED, SETTLED, FAILED }
    enum PaymentEvent { AUTHORIZE, SETTLE, FAIL }

    record DepositMoney(String accountId, long amount) implements Command<Long> {}
    record GetAccountBalance(String accountId) implements Query<Long> {}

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

    @Test
    void appendOnlyEventStoreViaFacade() {
        AppendOnlyEventStore store = EventMessagingKit.newEventStore();
        store.append("acc-100", 0, List.of(
                EventData.of("AccountOpened", "0"),
                EventData.of("Deposited", "500")
        ));

        assertEquals(2L, store.currentStreamVersion("acc-100"));
        assertEquals(2, store.readAll(1).size());
        assertThrows(OptimisticConcurrencyException.class, () ->
                store.append("acc-100", 1, List.of(EventData.of("Deposited", "100"))));
    }

    @Test
    void aggregateSnapshotManagerViaFacade() {
        AggregateSnapshotManager<Long> snapshots = EventMessagingKit.newSnapshotManager(2);
        assertTrue(EventMessagingKit.shouldSnapshot(10, 0, 10));
        assertFalse(EventMessagingKit.shouldSnapshot(15, 10, 10));

        snapshots.save("acc-100", 10, 1000L);
        snapshots.save("acc-100", 20, 2000L);
        snapshots.save("acc-100", 30, 3000L);

        assertEquals(2, snapshots.snapshotCount("acc-100"));
        assertEquals(2000L, snapshots.loadAtOrBefore("acc-100", 25).orElseThrow().state());
        assertEquals(3000L, snapshots.loadLatest("acc-100").orElseThrow().state());
    }

    @Test
    void projectionCheckpointRunnerViaFacade() {
        AppendOnlyEventStore store = EventMessagingKit.newEventStore();
        store.append("acc-1", 0, List.of(EventData.of("Deposited", "100"), EventData.of("Deposited", "250")));

        ProjectionCheckpointRunner runner = EventMessagingKit.newProjectionRunner(1);
        EventSource source = EventMessagingKit.asProjectionSource(store);
        AtomicInteger total = new AtomicInteger();

        ProjectionRunResult r1 = runner.catchUp("balance-proj", source, e -> total.addAndGet(Integer.parseInt(e.payload())));
        assertEquals(2L, r1.eventsProcessed());
        assertEquals(350, total.get());

        store.append("acc-1", 2, List.of(EventData.of("Deposited", "50")));
        ProjectionRunResult r2 = runner.catchUp("balance-proj", source, e -> total.addAndGet(Integer.parseInt(e.payload())));
        assertEquals(1L, r2.eventsProcessed());
        assertEquals(400, total.get());
    }

    @Test
    void cqrsCommandBusPipelineViaFacade() {
        List<String> logs = new ArrayList<>();
        CommandBus bus = EventMessagingKit.newCommandBus()
                .use(CommandMiddlewares.logging(logs::add))
                .use(CommandMiddlewares.validation(DepositMoney.class, c -> c.amount() > 0, "amount must be > 0"))
                .register(DepositMoney.class, c -> c.amount());

        assertEquals(500L, bus.dispatch(new DepositMoney("acc-1", 500L)));
        assertThrows(CommandValidationException.class, () -> bus.dispatch(new DepositMoney("acc-1", -10L)));
        assertEquals(List.of("START DepositMoney", "SUCCESS DepositMoney", "START DepositMoney",
                "FAILED DepositMoney: amount must be > 0"), logs);
    }

    @Test
    void cacheableQueryBusViaFacade() {
        Clock fixed = Clock.fixed(Instant.parse("2026-07-03T12:00:00Z"), ZoneOffset.UTC);
        AtomicInteger dbReads = new AtomicInteger();
        CacheableQueryBus queryBus = EventMessagingKit.newQueryBus(fixed)
                .register(GetAccountBalance.class, q -> {
                    dbReads.incrementAndGet();
                    return 7700L;
                }, Duration.ofMinutes(5));

        assertEquals(7700L, queryBus.ask(new GetAccountBalance("acc-1")));
        assertEquals(7700L, queryBus.ask(new GetAccountBalance("acc-1")));
        assertEquals(1, dbReads.get());
        assertEquals(1L, queryBus.stats().hits());
        assertEquals(1L, queryBus.stats().misses());
    }

    @Test
    void endToEndCqrsEventSourcingPipelineCombiningAllBatch2Skills() {
        AppendOnlyEventStore eventStore = EventMessagingKit.newEventStore();
        AggregateSnapshotManager<Long> snapshotManager = EventMessagingKit.newSnapshotManager(2);
        ProjectionCheckpointRunner projectionRunner = EventMessagingKit.newProjectionRunner(10);
        Map<String, Long> balanceReadModel = new HashMap<>();

        CommandBus commandBus = EventMessagingKit.newCommandBus()
                .use(CommandMiddlewares.validation(DepositMoney.class, c -> c.amount() > 0, "positive amount required"))
                .register(DepositMoney.class, cmd -> {
                    long currentVersion = eventStore.currentStreamVersion(cmd.accountId());
                    eventStore.append(cmd.accountId(), currentVersion,
                            List.of(EventData.of("Deposited", Long.toString(cmd.amount()))));
                    long newVersion = eventStore.currentStreamVersion(cmd.accountId());

                    long lastSnapVersion = snapshotManager.loadLatest(cmd.accountId())
                            .map(s -> s.version()).orElse(0L);
                    if (EventMessagingKit.shouldSnapshot(newVersion, lastSnapVersion, 2)) {
                        long balance = eventStore.readStream(cmd.accountId()).stream()
                                .mapToLong(e -> Long.parseLong(e.payload())).sum();
                        snapshotManager.save(cmd.accountId(), newVersion, balance);
                    }
                    return newVersion;
                });

        AtomicInteger readModelQueries = new AtomicInteger();
        CacheableQueryBus queryBus = EventMessagingKit.newQueryBus()
                .register(GetAccountBalance.class, q -> {
                    readModelQueries.incrementAndGet();
                    return balanceReadModel.getOrDefault(q.accountId(), 0L);
                }, Duration.ofMinutes(1));

        // 1. Dispatch 2 commands -> appends 2 events & triggers snapshot at version 2
        assertEquals(1L, commandBus.dispatch(new DepositMoney("acc-9", 1000L)));
        assertEquals(2L, commandBus.dispatch(new DepositMoney("acc-9", 500L)));
        assertEquals(1500L, snapshotManager.loadLatest("acc-9").orElseThrow().state());

        // 2. Project event store into read model
        EventSource source = EventMessagingKit.asProjectionSource(eventStore);
        projectionRunner.catchUp("acc-balance-view", source, e ->
                balanceReadModel.merge(e.streamId(), Long.parseLong(e.payload()), Long::sum));

        // 3. Query via cacheable query bus (miss then hit)
        assertEquals(1500L, queryBus.ask(new GetAccountBalance("acc-9")));
        assertEquals(1500L, queryBus.ask(new GetAccountBalance("acc-9")));
        assertEquals(1, readModelQueries.get());

        // 4. Append 3rd deposit, catch up projection, invalidate query cache, and re-read
        commandBus.dispatch(new DepositMoney("acc-9", 250L));
        projectionRunner.catchUp("acc-balance-view", source, e ->
                balanceReadModel.merge(e.streamId(), Long.parseLong(e.payload()), Long::sum));
        queryBus.invalidate(new GetAccountBalance("acc-9"));

        assertEquals(1750L, queryBus.ask(new GetAccountBalance("acc-9")));
        assertEquals(2, readModelQueries.get());
        assertEquals(3L, projectionRunner.currentCheckpoint("acc-balance-view"));
    }
}
