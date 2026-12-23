package com.msp.starter.eventmsg;

import com.msp.msg.cbr.ContentBasedMessageRouter;
import com.msp.msg.cbr.MessagePredicates;
import com.msp.msg.cbr.RoutableMessage;
import com.msp.msg.cbr.RoutingMode;
import com.msp.msg.cbr.RoutingResult;
import com.msp.msg.cloudevents.CloudEvent;
import com.msp.msg.commandbus.Command;
import com.msp.msg.commandbus.CommandBus;
import com.msp.msg.commandbus.CommandMiddlewares;
import com.msp.msg.commandbus.CommandValidationException;
import com.msp.msg.dagworkflow.DagWorkflow;
import com.msp.msg.dagworkflow.WorkflowContext;
import com.msp.msg.dagworkflow.WorkflowResults.TaskStatus;
import com.msp.msg.dagworkflow.WorkflowResults.WorkflowResult;
import com.msp.msg.dlq.DeadLetterReprocessor;
import com.msp.msg.dlq.FailureCategory;
import com.msp.msg.dlq.ReplayReport;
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
import com.msp.msg.resequencer.ResequenceResult;
import com.msp.msg.resequencer.SequencedMessage;
import com.msp.msg.resequencer.StreamResequencer;
import com.msp.msg.snapshot.AggregateSnapshotManager;
import com.msp.msg.splitter.AggregatedMessage;
import com.msp.msg.splitter.ChunkAcceptResult;
import com.msp.msg.splitter.MessageAggregator;
import com.msp.msg.splitter.MessageChunk;
import com.msp.msg.topicrouter.TopicWildcardRouter;
import com.msp.msg.upcaster.EventUpcasterChain;
import com.msp.msg.upcaster.VersionedEvent;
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

    @Test
    void domainEventUpcasterChainViaFacade() {
        EventUpcasterChain chain = EventMessagingKit.upcasterChainBuilder()
                .registerOneToOne("OrderPlaced", 1, 2, e -> e.withVersion(2, e.payload() + ",currency=KRW"))
                .registerOneToOne("OrderPlaced", 2, 3, e -> e.withVersion(3, e.payload() + ",v3=true"))
                .registerDrop("DeprecatedHeartbeat", 1, 2)
                .build();

        List<VersionedEvent> upcasted = chain.upcastAll(List.of(
                VersionedEvent.of("DeprecatedHeartbeat", 1, "ping"),
                VersionedEvent.of("OrderPlaced", 1, "orderId=77")
        ));

        assertEquals(1, upcasted.size());
        assertEquals(3, upcasted.get(0).schemaVersion());
        assertEquals("orderId=77,currency=KRW,v3=true", upcasted.get(0).payload());
    }

    @Test
    void deadLetterReprocessorViaFacade() {
        Clock fixed = Clock.fixed(Instant.parse("2026-08-20T00:00:00Z"), ZoneOffset.UTC);
        DeadLetterReprocessor dlq = EventMessagingKit.deadLetterReprocessorBuilder()
                .maxRetries(2)
                .baseDelay(Duration.ZERO)
                .clock(fixed)
                .build();

        dlq.enqueue("dlq-1", "orders.created", "{\"id\":1}", "Read timed out");
        dlq.enqueue("dlq-2", "orders.created", "{bad", "JSON deserialization failed");

        ReplayReport report = dlq.replay(
                EventMessagingKit.dlqFilterBuilder().category(FailureCategory.TIMEOUT).build(),
                msg -> true
        );

        assertEquals(1, report.replayedSucceeded());
        assertEquals(List.of("dlq-1"), report.succeededIds());
        assertEquals(1, dlq.size());
    }

    @Test
    void contentBasedMessageRouterViaFacade() {
        List<String> routed = new ArrayList<>();
        ContentBasedMessageRouter router = EventMessagingKit.contentBasedRouterBuilder()
                .mode(RoutingMode.ALL_MATCH)
                .rule("vip", 1, "orders.vip", MessagePredicates.payloadGreaterThan("amount", 100_000))
                .rule("audit", 10, "orders.audit", MessagePredicates.headerEquals("region", "KR"))
                .channel("orders.vip", m -> routed.add("vip:" + m.messageId()))
                .channel("orders.audit", m -> routed.add("audit:" + m.messageId()))
                .build();

        RoutableMessage msg = EventMessagingKit.routableMessageBuilder("msg-500")
                .header("region", "KR")
                .field("amount", 150_000)
                .build();

        RoutingResult res = router.route(msg);
        assertEquals(List.of("orders.vip", "orders.audit"), res.matchedChannels());
        assertEquals(List.of("vip:msg-500", "audit:msg-500"), routed);
    }

    @Test
    void messageSplitterAndAggregatorViaFacade() {
        List<MessageChunk<String>> chunks = EventMessagingKit.splitBatch("batch-9", List.of("a", "b", "c", "d", "e"), 2);
        MessageAggregator<String> aggregator = EventMessagingKit.<String>messageAggregatorBuilder().build();

        assertEquals(ChunkAcceptResult.Status.ACCEPTED, aggregator.accept(chunks.get(2)).status());
        assertEquals(ChunkAcceptResult.Status.ACCEPTED, aggregator.accept(chunks.get(0)).status());
        ChunkAcceptResult<String> done = aggregator.accept(chunks.get(1));

        assertEquals(ChunkAcceptResult.Status.COMPLETED, done.status());
        AggregatedMessage<String> aggregated = done.aggregatedMessage().orElseThrow();
        assertEquals(List.of("a", "b", "c", "d", "e"), aggregated.items());
    }

    @Test
    void streamResequencerViaFacade() {
        StreamResequencer<String> resequencer = EventMessagingKit.<String>streamResequencerBuilder().build();

        assertTrue(resequencer.offer("stream-1", 3, "c").emitted().isEmpty());
        assertTrue(resequencer.offer("stream-1", 2, "b").emitted().isEmpty());
        ResequenceResult<String> res = resequencer.offer("stream-1", 1, "a");

        assertEquals(List.of("a", "b", "c"), res.emitted().stream().map(SequencedMessage::payload).toList());
        assertEquals(4L, res.nextExpectedSequence());
    }

    @Test
    void endToEndBatch3EipPipelineCombiningAllFiveNewSkills() {
        // 1. Upcast legacy v1 batch event -> v2
        EventUpcasterChain upcaster = EventMessagingKit.upcasterChainBuilder()
                .registerOneToOne("OrderBatch", 1, 2, e -> e.withVersion(2, e.payload() + ",item4"))
                .build();
        VersionedEvent v2 = upcaster.upcast(VersionedEvent.of("OrderBatch", 1, "item1,item2,item3")).get(0);

        // 2. Split v2 batch into correlated chunks & reassemble out-of-order
        List<MessageChunk<String>> chunks = EventMessagingKit.splitBatch("corr-e2e", List.of(v2.payload().split(",")), 2);
        MessageAggregator<String> aggregator = EventMessagingKit.<String>messageAggregatorBuilder().build();
        aggregator.accept(chunks.get(1));
        AggregatedMessage<String> reassembled = aggregator.accept(chunks.get(0)).aggregatedMessage().orElseThrow();

        // 3. Resequence out-of-order stream notifications & route via Content-Based Router with DLQ fallback
        StreamResequencer<String> resequencer = EventMessagingKit.<String>streamResequencerBuilder().build();
        List<String> routedOrders = new ArrayList<>();
        DeadLetterReprocessor dlq = EventMessagingKit.deadLetterReprocessorBuilder()
                .baseDelay(Duration.ZERO)
                .build();

        ContentBasedMessageRouter router = EventMessagingKit.contentBasedRouterBuilder()
                .rule("valid-item", 1, "items.process", MessagePredicates.payloadContains("item", "item"))
                .deadLetterChannel("items.dlq")
                .channel("items.process", m -> routedOrders.add(m.payloadString("item")))
                .channel("items.dlq", m -> dlq.enqueue(m.messageId(), "items", m.payloadString("item"), "Validation error"))
                .build();

        // Feed reassembled items out-of-order (seq 2, 3, 4, then 1) into resequencer
        resequencer.offer("batch-stream", 2, reassembled.items().get(1));
        resequencer.offer("batch-stream", 3, reassembled.items().get(2));
        resequencer.offer("batch-stream", 4, reassembled.items().get(3));
        ResequenceResult<String> ordered = resequencer.offer("batch-stream", 1, reassembled.items().get(0));

        for (SequencedMessage<String> seqMsg : ordered.emitted()) {
            router.route(EventMessagingKit.routableMessageBuilder("id-" + seqMsg.sequenceNumber())
                    .field("item", seqMsg.payload())
                    .build());
        }
        // Also send one unroutable message to verify DLQ capture & replay
        router.route(EventMessagingKit.routableMessageBuilder("id-bad").field("item", "unknown").build());

        assertEquals(List.of("item1", "item2", "item3", "item4"), routedOrders);
        assertEquals(1, dlq.size());
        assertEquals(1, dlq.replay(EventMessagingKit.dlqFilterBuilder().build(), m -> true).replayedSucceeded());
        assertEquals(0, dlq.size());
    }

    @Test
    void batch4MessagingSkillsViaFacade() throws InterruptedException {
        var claimStore = EventMessagingKit.newClaimCheckStore(Duration.ofMinutes(5));
        var ticket = claimStore.checkInUtf8("big-payload");
        assertEquals("big-payload", claimStore.claimUtf8(ticket.claimId()).orElseThrow());

        var assigner = EventMessagingKit.newPartitionAssigner(6);
        int part = assigner.partitionFor("order-1");
        assertTrue(part >= 0 && part < 6);

        var rebalanced = EventMessagingKit.rebalancePartitions(
                com.msp.msg.rebalance.ConsumerGroupRebalancer.Strategy.ROUND_ROBIN, List.of("c1", "c2"), 4);
        assertEquals(List.of(0, 2), rebalanced.get("c1"));

        var inbox = EventMessagingKit.newTransactionalInbox(2, Duration.ofSeconds(1));
        assertTrue(inbox.receive("msg-1", "Created", "{}"));
        assertEquals(1, inbox.pollAndProcess(10, r -> {}).succeeded());

        AtomicInteger count = new AtomicInteger();
        try (var pool = EventMessagingKit.<String>newCompetingConsumersPool(2, 16, 2, s -> count.incrementAndGet())) {
            pool.submit("task-1");
            assertTrue(pool.awaitIdle(2000));
            assertEquals(1, count.get());
        }
    }

    @Test
    void batch5MessagingSkillsViaFacade() {
        var sc = EventMessagingKit.newStatechart("CHILD")
                .defineState("CHILD", "PARENT")
                .addTransition("PARENT", "ABORT", "ABORTED");
        assertTrue(sc.trigger("ABORT"));
        assertEquals("ABORTED", sc.currentState());

        var saga = EventMessagingKit.newSagaChoreographyTracker();
        saga.start("s1", List.of("A"), Instant.parse("2026-12-15T01:00:00Z"));
        assertEquals(com.msp.msg.sagachoreo.SagaChoreographyTracker.Status.COMPLETED,
                saga.recordEvent("s1", "A").status());

        var wf = EventMessagingKit.newApprovalWorkflow(List.of(
                new com.msp.msg.approval.ApprovalWorkflowChain.Stage("s1", java.util.Set.of("u1"), 1)));
        assertEquals(com.msp.msg.approval.ApprovalWorkflowChain.WorkflowStatus.APPROVED, wf.approve("u1"));

        var pm = EventMessagingKit.<String, String, String>newProcessManager(
                (st, ev) -> new com.msp.msg.procmanager.ProcessManagerEngine.TransitionResult<>("END", List.of("CMD"), true));
        pm.start("c1", "INIT");
        assertEquals(List.of("CMD"), pm.handleEvent("c1", "GO"));

        var sched = EventMessagingKit.<String>newTieredDelayScheduler(List.of(Duration.ofSeconds(5)));
        Instant t0 = Instant.parse("2026-12-15T00:00:00Z");
        sched.scheduleTier("m1", "x", 0, t0);
        assertEquals(1, sched.drainDue(t0.plusSeconds(5)).size());
    }

    @Test
    void batch6MessagingSkillsViaFacade() {
        var pd = EventMessagingKit.<String>newPriorityTopicDispatcher();
        pd.publish("t", 1, "low");
        pd.publish("t", 9, "high");
        assertEquals("high", pd.poll("t").orElseThrow().payload());

        var hub = EventMessagingKit.<String>newBroadcastFanoutHub();
        hub.subscribe("sub1", m -> {});
        assertEquals(1, hub.broadcast("hi").deliveredCount());

        var corr = EventMessagingKit.<String>newRequestReplyCorrelator();
        var fut = corr.register("c1", Duration.ofSeconds(5));
        assertTrue(corr.complete("c1", "ok"));
        assertEquals("ok", fut.join());

        var reg = EventMessagingKit.newSchemaEnvelopeRegistry();
        reg.register("ev", java.util.Set.of("id"));
        assertEquals(1, reg.wrapAndValidate("ev", 1, Map.of("id", 1)).schemaVersion());

        var pq = EventMessagingKit.<String>newPoisonPillQuarantine(1);
        assertTrue(pq.recordFailure("m1", "bad", "err"));
    }

    @Test
    void batch7MessagingSkillsViaFacade() {
        var evs = List.of(
                new com.msp.msg.auditdiff.EventSourcingAuditDiff.DomainEvent(1, "C", Map.of("s", "A")),
                new com.msp.msg.auditdiff.EventSourcingAuditDiff.DomainEvent(2, "U", Map.of("s", "B")));
        assertEquals(1, EventMessagingKit.diffEventSourcingVersions(evs, 1, 2, (st, e) -> st.putAll(e.payload())).changes().size());

        var win = EventMessagingKit.<String>newOutOfOrderDedupWindow(Duration.ofSeconds(5));
        win.ingest(new com.msp.msg.ooowindow.OutOfOrderDedupWindow.TimedEvent<>("e1", Instant.EPOCH.plusSeconds(10), "x"));
        assertEquals(1, win.flushAll().size());

        var ack = EventMessagingKit.newBatchAckOffsetTracker(0);
        ack.ack(1);
        assertEquals(1L, ack.ack(0).orElseThrow());

        var wq = EventMessagingKit.newWebhookDeliveryQueue(java.time.Clock.systemUTC(), 3, Duration.ofSeconds(1), 2);
        wq.enqueue("t1", "https://h", "{}");
        assertEquals(1, wq.pollDue(5).size());

        var pref = new com.msp.msg.notifrouter.NotificationChannelRouter.UserPreference(
                java.util.Set.of(com.msp.msg.notifrouter.NotificationChannelRouter.Channel.EMAIL),
                null, null, java.util.Set.of());
        var rd = EventMessagingKit.routeNotificationChannels(
                List.of(com.msp.msg.notifrouter.NotificationChannelRouter.Channel.EMAIL),
                com.msp.msg.notifrouter.NotificationChannelRouter.Priority.NORMAL, pref, java.time.LocalTime.NOON);
        assertEquals(1, rd.deliverNow().size());
    }

    @Test
    void batch8MessagingSkillsViaFacade() {
        var digest = EventMessagingKit.newNotificationDigestBatcher(java.time.Clock.systemUTC(), Duration.ofMinutes(5), 1);
        assertNotNull(digest.submit("u1", "c", "hi"));

        var sse = EventMessagingKit.newSseTopicMultiplexer();
        sse.subscribe("t", "c1", f -> {});
        assertEquals(1, sse.publish("t", "ev", "ok"));

        var broker = EventMessagingKit.<String>newBackpressureBroker();
        var sub = broker.subscribe("t", "s1", 2, com.msp.msg.pubsubbp.BackpressurePubSubBroker.DropPolicy.DROP_OLDEST);
        broker.publish("t", "m1");
        assertEquals("m1", sub.poll().orElseThrow());

        var joiner = EventMessagingKit.<String, String, String>newEventTimeJoiner(Duration.ofSeconds(10));
        joiner.onLeft("k1", Instant.EPOCH, "L");
        assertEquals(1, joiner.onRight("k1", Instant.EPOCH.plusSeconds(2), "R").size());

        var cep = EventMessagingKit.newCepSequenceMatcher("A", "B", "C", Duration.ofMinutes(1));
        cep.process(new com.msp.msg.cep.CepSequencePatternMatcher.Event("k", "A", Instant.EPOCH));
        assertTrue(cep.process(new com.msp.msg.cep.CepSequencePatternMatcher.Event("k", "B", Instant.EPOCH.plusSeconds(5))).isPresent());
    }

    @Test
    void batch9MessagingSkillsViaFacade() {
        var feed = EventMessagingKit.<String>newChangeFeedStreamer();
        feed.append("e1", "v1", Instant.EPOCH);
        assertEquals(1, feed.poll(0, 10).events().size());

        var dedup = EventMessagingKit.<String>newCommandIdempotencyDedup(Clock.systemUTC(), Duration.ofMinutes(1));
        assertFalse(dedup.executeOnce("c", "p", () -> "ok").deduplicated());
        assertTrue(dedup.executeOnce("c", "p", () -> "ok2").deduplicated());

        var hdrs = EventMessagingKit.recordRetryFailureHeaders(Map.of(), "orders", "err", Instant.EPOCH);
        assertEquals("1", hdrs.get(com.msp.msg.retryhdr.RetryHeaderPropagator.HEADER_RETRY_COUNT));

        var hmac = EventMessagingKit.newEnvelopeHmacIntegrity("sec".getBytes(java.nio.charset.StandardCharsets.UTF_8));
        assertTrue(hmac.verify(hmac.sign("1", "t", 1L, "body")));

        var bus = EventMessagingKit.<String>newTenantIsolatedEventBus(5);
        assertTrue(bus.publish("t1", "hello"));
    }

    @Test
    void batch10MessagingSkillsViaFacade() {
        assertEquals(List.of("a"), EventMessagingKit.parseWorkflowYaml("name: w\nsteps:\n  - id: a\n    action: x\n").executionOrder());
        var q = EventMessagingKit.<String>newVisibilityTimeoutQueue(Clock.systemUTC(), Duration.ofSeconds(10), 2);
        q.enqueue("1", "job");
        assertTrue(q.poll().isPresent());
        var br = EventMessagingKit.newCronEventTriggerBridge()
                .register(new com.msp.msg.cronevt.CronEventTriggerBridge.ScheduleRule("e", 60, "{}"));
        assertEquals(1, br.tick(Instant.ofEpochSecond(60), ev -> {}).size());
        assertEquals(1, EventMessagingKit.newReplayRateController(1).takeBatch(List.of("x", "y"), 0).size());
        assertEquals(1L, EventMessagingKit.summarizeDeadLetters(
                List.of(new com.msp.msg.dlqsummary.DeadLetterAlertSummarizer.DlqItem("t", "E", "m")), 3).totalItems());
    }
}
