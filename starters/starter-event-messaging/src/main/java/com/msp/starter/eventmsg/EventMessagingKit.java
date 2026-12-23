package com.msp.starter.eventmsg;

import com.msp.msg.cbr.ContentBasedMessageRouter;
import com.msp.msg.cbr.RoutableMessage;
import com.msp.msg.cloudevents.CloudEvent;
import com.msp.msg.cloudevents.CloudEventCodec;
import com.msp.msg.commandbus.CommandBus;
import com.msp.msg.dagworkflow.DagWorkflow;
import com.msp.msg.dagworkflow.WorkflowContext;
import com.msp.msg.dlq.DeadLetterReprocessor;
import com.msp.msg.dlq.DlqFilter;
import com.msp.msg.eventstore.AppendOnlyEventStore;
import com.msp.msg.fsm.StateMachine;
import com.msp.msg.idempotentconsumer.IdempotentConsumerStore;
import com.msp.msg.projection.CheckpointStore;
import com.msp.msg.projection.EventSource;
import com.msp.msg.projection.ProjectedEvent;
import com.msp.msg.projection.ProjectionCheckpointRunner;
import com.msp.msg.querybus.CacheableQueryBus;
import com.msp.msg.resequencer.StreamResequencer;
import com.msp.msg.snapshot.AggregateSnapshotManager;
import com.msp.msg.splitter.MessageAggregator;
import com.msp.msg.splitter.MessageChunk;
import com.msp.msg.splitter.MessageSplitter;
import com.msp.msg.topicrouter.TopicWildcardRouter;
import com.msp.msg.claimcheck.ClaimCheckPayloadStore;
import com.msp.msg.competing.CompetingConsumersPool;
import com.msp.msg.inbox.TransactionalInboxPoller;
import com.msp.msg.partition.PartitionKeyHashAssigner;
import com.msp.msg.rebalance.ConsumerGroupRebalancer;
import com.msp.msg.upcaster.EventUpcasterChain;

import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Unified Facade for {@code starter-event-messaging} (Group G13 — Messaging, Event Sourcing, CQRS, EIP & Workflows).
 *
 * <p>Aggregates 15 zero-dependency Java 21 skills:
 * <ol>
 *   <li>CNCF CloudEvents v1.0 Codec ({@code com.msp.msg.cloudevents})</li>
 *   <li>AMQP/MQTT Topic Wildcard Router ({@code com.msp.msg.topicrouter})</li>
 *   <li>Declarative Finite State Machine Engine ({@code com.msp.msg.fsm})</li>
 *   <li>Parallel DAG Workflow Executor ({@code com.msp.msg.dagworkflow})</li>
 *   <li>TTL Idempotent Consumer Store ({@code com.msp.msg.idempotentconsumer})</li>
 *   <li>Optimistic-Concurrency Append-Only Event Store ({@code com.msp.msg.eventstore})</li>
 *   <li>Aggregate Snapshot Manager ({@code com.msp.msg.snapshot})</li>
 *   <li>Resumable Projection Checkpoint Runner ({@code com.msp.msg.projection})</li>
 *   <li>CQRS Command Bus Pipeline ({@code com.msp.msg.commandbus})</li>
 *   <li>Cacheable CQRS Query Bus ({@code com.msp.msg.querybus})</li>
 *   <li>Domain Event Upcaster Chain ({@code com.msp.msg.upcaster})</li>
 *   <li>Dead-Letter Queue Reprocessor ({@code com.msp.msg.dlq})</li>
 *   <li>Content-Based Message Router ({@code com.msp.msg.cbr})</li>
 *   <li>Message Splitter &amp; Correlation-ID Aggregator ({@code com.msp.msg.splitter})</li>
 *   <li>Ordered Stream Resequencer ({@code com.msp.msg.resequencer})</li>
 * </ol>
 */
public final class EventMessagingKit {

    private EventMessagingKit() {
    }

    // --- 1. CloudEvents v1.0 Codec ---

    public static CloudEvent.Builder cloudEventBuilder() {
        return CloudEvent.builder();
    }

    public static String toCloudEventJson(CloudEvent event) {
        return CloudEventCodec.toJson(event);
    }

    public static CloudEvent fromCloudEventJson(String json) {
        return CloudEventCodec.fromJson(json);
    }

    public static Map<String, String> toCloudEventHeaders(CloudEvent event) {
        return CloudEventCodec.toBinaryHeaders(event);
    }

    public static CloudEvent fromCloudEventHeaders(Map<String, String> headers, String body) {
        return CloudEventCodec.fromBinaryHeaders(headers, body);
    }

    // --- 2. Topic Wildcard Router ---

    public static <T> TopicWildcardRouter<T> newTopicRouter() {
        return new TopicWildcardRouter<>();
    }

    public static <T> TopicWildcardRouter<T> newTopicRouter(char delimiter) {
        return new TopicWildcardRouter<>(delimiter);
    }

    public static boolean matchesTopic(String pattern, String topic) {
        return TopicWildcardRouter.matches(pattern, topic);
    }

    // --- 3. Declarative Finite State Machine (FSM) ---

    public static <S, E, C> StateMachine.Builder<S, E, C> stateMachineBuilder(S initialState) {
        return StateMachine.builder(initialState);
    }

    // --- 4. Dependency DAG Workflow Executor ---

    public static DagWorkflow.Builder dagWorkflowBuilder() {
        return DagWorkflow.builder();
    }

    public static WorkflowContext newWorkflowContext() {
        return new WorkflowContext();
    }

    // --- 5. Idempotent Consumer Store ---

    public static IdempotentConsumerStore newIdempotentStore(Duration ttl) {
        return new IdempotentConsumerStore(ttl);
    }

    public static IdempotentConsumerStore newIdempotentStore(Duration ttl, Clock clock) {
        return new IdempotentConsumerStore(ttl, clock);
    }

    // --- 6. Append-Only Event Store ---

    public static AppendOnlyEventStore newEventStore() {
        return new AppendOnlyEventStore();
    }

    public static AppendOnlyEventStore newEventStore(Clock clock) {
        return new AppendOnlyEventStore(clock);
    }

    // --- 7. Aggregate Snapshot Manager ---

    public static <T> AggregateSnapshotManager<T> newSnapshotManager() {
        return new AggregateSnapshotManager<>();
    }

    public static <T> AggregateSnapshotManager<T> newSnapshotManager(int maxSnapshotsPerAggregate) {
        return new AggregateSnapshotManager<>(maxSnapshotsPerAggregate);
    }

    public static <T> AggregateSnapshotManager<T> newSnapshotManager(int maxSnapshotsPerAggregate, Clock clock) {
        return new AggregateSnapshotManager<>(maxSnapshotsPerAggregate, clock);
    }

    public static boolean shouldSnapshot(long currentVersion, long lastSnapshotVersion, long interval) {
        return AggregateSnapshotManager.shouldSnapshot(currentVersion, lastSnapshotVersion, interval);
    }

    // --- 8. Projection Checkpoint Runner ---

    public static ProjectionCheckpointRunner newProjectionRunner() {
        return new ProjectionCheckpointRunner();
    }

    public static ProjectionCheckpointRunner newProjectionRunner(int batchSize) {
        return new ProjectionCheckpointRunner(batchSize);
    }

    public static ProjectionCheckpointRunner newProjectionRunner(CheckpointStore checkpointStore, int batchSize) {
        return new ProjectionCheckpointRunner(checkpointStore, batchSize);
    }

    /**
     * Adapts an {@link AppendOnlyEventStore} as a projection {@link EventSource}.
     */
    public static EventSource asProjectionSource(AppendOnlyEventStore eventStore) {
        return (fromGlobalSeq, batchSize) -> eventStore.readAll(fromGlobalSeq, batchSize).stream()
                .map(e -> new ProjectedEvent(e.globalSequence(), e.streamId(), e.eventType(), e.payload()))
                .toList();
    }

    // --- 9. CQRS Command Bus Pipeline ---

    public static CommandBus newCommandBus() {
        return new CommandBus();
    }

    // --- 10. Cacheable CQRS Query Bus ---

    public static CacheableQueryBus newQueryBus() {
        return new CacheableQueryBus();
    }

    public static CacheableQueryBus newQueryBus(Clock clock) {
        return new CacheableQueryBus(clock);
    }

    // --- 11. Domain Event Upcaster Chain ---

    public static EventUpcasterChain.Builder upcasterChainBuilder() {
        return EventUpcasterChain.builder();
    }

    // --- 12. Dead-Letter Reprocessor ---

    public static DeadLetterReprocessor.Builder deadLetterReprocessorBuilder() {
        return DeadLetterReprocessor.builder();
    }

    public static DlqFilter.Builder dlqFilterBuilder() {
        return DlqFilter.builder();
    }

    // --- 13. Content-Based Message Router ---

    public static ContentBasedMessageRouter.Builder contentBasedRouterBuilder() {
        return ContentBasedMessageRouter.builder();
    }

    public static RoutableMessage.Builder routableMessageBuilder(String messageId) {
        return RoutableMessage.builder(messageId);
    }

    // --- 14. Message Splitter & Aggregator ---

    public static MessageSplitter newMessageSplitter(int chunkSize) {
        return new MessageSplitter(chunkSize);
    }

    public static <T> List<MessageChunk<T>> splitBatch(String correlationId, List<T> items, int chunkSize) {
        return MessageSplitter.split(correlationId, items, chunkSize);
    }

    public static <T> MessageAggregator.Builder<T> messageAggregatorBuilder() {
        return MessageAggregator.builder();
    }

    // --- 15. Ordered Stream Resequencer ---

    public static <T> StreamResequencer.Builder<T> streamResequencerBuilder() {
        return StreamResequencer.builder();
    }

    // --- 16. Claim-Check Payload Store (Batch 4) ---

    public static ClaimCheckPayloadStore newClaimCheckStore(Duration ttl) {
        return new ClaimCheckPayloadStore(ttl);
    }

    // --- 17. Competing Consumers Pool ---

    public static <T> CompetingConsumersPool<T> newCompetingConsumersPool(int workers, int capacity, int maxAttempts, Consumer<T> handler) {
        return new CompetingConsumersPool<>(workers, capacity, maxAttempts, handler);
    }

    // --- 18. Partition Key Hash Assigner ---

    public static PartitionKeyHashAssigner newPartitionAssigner(int partitionCount) {
        return new PartitionKeyHashAssigner(partitionCount);
    }

    // --- 19. Consumer Group Rebalancer ---

    public static Map<String, List<Integer>> rebalancePartitions(ConsumerGroupRebalancer.Strategy strategy,
                                                                 List<String> members, int partitionCount) {
        return ConsumerGroupRebalancer.assign(strategy, members, partitionCount);
    }

    // --- 20. Transactional Inbox Poller ---

    public static TransactionalInboxPoller newTransactionalInbox(int maxAttempts, Duration retryBackoff) {
        return new TransactionalInboxPoller(maxAttempts, retryBackoff);
    }

    // --- 21. Hierarchical Statechart (Batch 5) ---

    public static com.msp.msg.statechart.HierarchicalStatechart newStatechart(String initialState) {
        return new com.msp.msg.statechart.HierarchicalStatechart(initialState);
    }

    // --- 22. Saga Choreography Tracker (Batch 5) ---

    public static com.msp.msg.sagachoreo.SagaChoreographyTracker newSagaChoreographyTracker() {
        return new com.msp.msg.sagachoreo.SagaChoreographyTracker();
    }

    // --- 23. Approval Workflow Chain (Batch 5) ---

    public static com.msp.msg.approval.ApprovalWorkflowChain newApprovalWorkflow(
            List<com.msp.msg.approval.ApprovalWorkflowChain.Stage> stages) {
        return new com.msp.msg.approval.ApprovalWorkflowChain(stages);
    }

    // --- 24. Long-Running Process Manager (Batch 5) ---

    public static <S, E, C> com.msp.msg.procmanager.ProcessManagerEngine<S, E, C> newProcessManager(
            java.util.function.BiFunction<S, E, com.msp.msg.procmanager.ProcessManagerEngine.TransitionResult<S, C>> handler) {
        return new com.msp.msg.procmanager.ProcessManagerEngine<>(handler);
    }

    // --- 25. Tiered Delay Scheduler (Batch 5) ---

    public static <T> com.msp.msg.delaysched.TieredDelayScheduler<T> newTieredDelayScheduler(List<Duration> tiers) {
        return new com.msp.msg.delaysched.TieredDelayScheduler<>(tiers);
    }

    // --- 26. Priority Topic Dispatcher (Batch 6) ---

    public static <T> com.msp.msg.prioritytopic.PriorityTopicDispatcher<T> newPriorityTopicDispatcher() {
        return new com.msp.msg.prioritytopic.PriorityTopicDispatcher<>();
    }

    // --- 27. Broadcast Fan-Out Hub (Batch 6) ---

    public static <T> com.msp.msg.fanout.BroadcastFanoutHub<T> newBroadcastFanoutHub() {
        return new com.msp.msg.fanout.BroadcastFanoutHub<>();
    }

    // --- 28. Request-Reply Correlator (Batch 6) ---

    public static <R> com.msp.msg.reqreply.RequestReplyCorrelator<R> newRequestReplyCorrelator() {
        return new com.msp.msg.reqreply.RequestReplyCorrelator<>();
    }

    // --- 29. Schema Envelope Registry (Batch 6) ---

    public static com.msp.msg.schemaenv.SchemaEnvelopeRegistry newSchemaEnvelopeRegistry() {
        return new com.msp.msg.schemaenv.SchemaEnvelopeRegistry();
    }

    // --- 30. Poison-Pill Quarantine (Batch 6) ---

    public static <T> com.msp.msg.poisonpill.PoisonPillQuarantine<T> newPoisonPillQuarantine(int maxFailures) {
        return new com.msp.msg.poisonpill.PoisonPillQuarantine<>(maxFailures);
    }

    // --- 31. Event Sourcing Audit Diff (Batch 7) ---

    public static com.msp.msg.auditdiff.EventSourcingAuditDiff.AuditDiffResult diffEventSourcingVersions(
            List<com.msp.msg.auditdiff.EventSourcingAuditDiff.DomainEvent> events,
            long fromVersion, long toVersion,
            java.util.function.BiConsumer<Map<String, Object>, com.msp.msg.auditdiff.EventSourcingAuditDiff.DomainEvent> reducer) {
        return com.msp.msg.auditdiff.EventSourcingAuditDiff.diffBetweenVersions(events, fromVersion, toVersion, reducer);
    }

    // --- 32. Out-Of-Order Dedup Window (Batch 7) ---

    public static <T> com.msp.msg.ooowindow.OutOfOrderDedupWindow<T> newOutOfOrderDedupWindow(Duration allowedLateness) {
        return new com.msp.msg.ooowindow.OutOfOrderDedupWindow<>(allowedLateness);
    }

    // --- 33. Batch ACK Offset Tracker (Batch 7) ---

    public static com.msp.msg.ackoffset.BatchAckOffsetTracker newBatchAckOffsetTracker(long initialNextOffset) {
        return new com.msp.msg.ackoffset.BatchAckOffsetTracker(initialNextOffset);
    }

    // --- 34. Webhook Delivery Queue (Batch 7) ---

    public static com.msp.msg.webhookq.WebhookDeliveryQueue newWebhookDeliveryQueue(
            java.time.Clock clock, int maxAttempts, Duration initialBackoff, int consecutiveFailuresToDisable) {
        return new com.msp.msg.webhookq.WebhookDeliveryQueue(clock, maxAttempts, initialBackoff, consecutiveFailuresToDisable);
    }

    // --- 35. Notification Channel Router (Batch 7) ---

    public static com.msp.msg.notifrouter.NotificationChannelRouter.RoutingDecision routeNotificationChannels(
            List<com.msp.msg.notifrouter.NotificationChannelRouter.Channel> channels,
            com.msp.msg.notifrouter.NotificationChannelRouter.Priority priority,
            com.msp.msg.notifrouter.NotificationChannelRouter.UserPreference pref,
            java.time.LocalTime userLocalTime) {
        return com.msp.msg.notifrouter.NotificationChannelRouter.route(channels, priority, pref, userLocalTime);
    }

    // --- 36–40. Batch 8 Expansion ---

    public static com.msp.msg.digest.NotificationDigestBatcher newNotificationDigestBatcher(
            java.time.Clock clock, Duration window, int maxBatchSize) {
        return new com.msp.msg.digest.NotificationDigestBatcher(clock, window, maxBatchSize);
    }

    public static com.msp.msg.ssemux.SseTopicMultiplexer newSseTopicMultiplexer() {
        return new com.msp.msg.ssemux.SseTopicMultiplexer();
    }

    public static <T> com.msp.msg.pubsubbp.BackpressurePubSubBroker<T> newBackpressureBroker() {
        return new com.msp.msg.pubsubbp.BackpressurePubSubBroker<>();
    }

    public static <K, L, R> com.msp.msg.timejoin.EventTimeStreamJoiner<K, L, R> newEventTimeJoiner(Duration joinWindow) {
        return new com.msp.msg.timejoin.EventTimeStreamJoiner<>(joinWindow);
    }

    public static com.msp.msg.cep.CepSequencePatternMatcher newCepSequenceMatcher(
            String startType, String endType, String forbiddenBetweenType, Duration maxWindow) {
        return new com.msp.msg.cep.CepSequencePatternMatcher(startType, endType, forbiddenBetweenType, maxWindow);
    }

    // --- 41–45. Batch 9 Expansion ---

    public static <T> com.msp.msg.changefeed.ChangeFeedCursorStreamer<T> newChangeFeedStreamer() {
        return new com.msp.msg.changefeed.ChangeFeedCursorStreamer<>();
    }

    public static <R> com.msp.msg.cmddedup.CommandIdempotencyDedup<R> newCommandIdempotencyDedup(
            java.time.Clock clock, Duration ttl) {
        return new com.msp.msg.cmddedup.CommandIdempotencyDedup<>(clock, ttl);
    }

    public static Map<String, String> recordRetryFailureHeaders(
            Map<String, String> headers, String originalTopic, String error, java.time.Instant now) {
        return com.msp.msg.retryhdr.RetryHeaderPropagator.recordFailure(headers, originalTopic, error, now);
    }

    public static com.msp.msg.envhmac.MessageEnvelopeHmacIntegrity newEnvelopeHmacIntegrity(byte[] secretKey) {
        return new com.msp.msg.envhmac.MessageEnvelopeHmacIntegrity(secretKey);
    }

    public static <T> com.msp.msg.tenantbus.TenantIsolatedEventBus<T> newTenantIsolatedEventBus(long maxEventsPerTenant) {
        return new com.msp.msg.tenantbus.TenantIsolatedEventBus<>(maxEventsPerTenant);
    }

    // --- 46–50. Batch 10 Expansion ---

    public static com.msp.msg.wfyaml.WorkflowDslYamlLoader.WorkflowDef parseWorkflowYaml(String yaml) {
        return com.msp.msg.wfyaml.WorkflowDslYamlLoader.parse(yaml);
    }

    public static <T> com.msp.msg.visqueue.VisibilityTimeoutJobQueue<T> newVisibilityTimeoutQueue(
            java.time.Clock clock, Duration visibilityTimeout, int maxReceiveCount) {
        return new com.msp.msg.visqueue.VisibilityTimeoutJobQueue<>(clock, visibilityTimeout, maxReceiveCount);
    }

    public static com.msp.msg.cronevt.CronEventTriggerBridge newCronEventTriggerBridge() {
        return new com.msp.msg.cronevt.CronEventTriggerBridge();
    }

    public static com.msp.msg.replayrate.EventReplayRateController newReplayRateController(int maxEventsPerSecond) {
        return new com.msp.msg.replayrate.EventReplayRateController(maxEventsPerSecond);
    }

    public static com.msp.msg.dlqsummary.DeadLetterAlertSummarizer.Summary summarizeDeadLetters(
            List<com.msp.msg.dlqsummary.DeadLetterAlertSummarizer.DlqItem> items, int maxGroups) {
        return com.msp.msg.dlqsummary.DeadLetterAlertSummarizer.summarize(items, maxGroups);
    }
}
