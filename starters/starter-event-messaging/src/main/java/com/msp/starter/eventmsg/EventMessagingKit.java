package com.msp.starter.eventmsg;

import com.msp.msg.cloudevents.CloudEvent;
import com.msp.msg.cloudevents.CloudEventCodec;
import com.msp.msg.commandbus.CommandBus;
import com.msp.msg.dagworkflow.DagWorkflow;
import com.msp.msg.dagworkflow.WorkflowContext;
import com.msp.msg.eventstore.AppendOnlyEventStore;
import com.msp.msg.fsm.StateMachine;
import com.msp.msg.idempotentconsumer.IdempotentConsumerStore;
import com.msp.msg.projection.CheckpointStore;
import com.msp.msg.projection.EventSource;
import com.msp.msg.projection.ProjectedEvent;
import com.msp.msg.projection.ProjectionCheckpointRunner;
import com.msp.msg.querybus.CacheableQueryBus;
import com.msp.msg.snapshot.AggregateSnapshotManager;
import com.msp.msg.topicrouter.TopicWildcardRouter;

import java.time.Clock;
import java.time.Duration;
import java.util.Map;

/**
 * Unified Facade for {@code starter-event-messaging} (Group G13 — Messaging, Event Sourcing, CQRS & Workflows).
 *
 * <p>Aggregates 10 zero-dependency Java 21 skills:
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
}
