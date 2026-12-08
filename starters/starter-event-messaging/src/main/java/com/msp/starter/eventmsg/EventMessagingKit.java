package com.msp.starter.eventmsg;

import com.msp.msg.cloudevents.CloudEvent;
import com.msp.msg.cloudevents.CloudEventCodec;
import com.msp.msg.dagworkflow.DagWorkflow;
import com.msp.msg.dagworkflow.WorkflowContext;
import com.msp.msg.fsm.StateMachine;
import com.msp.msg.idempotentconsumer.IdempotentConsumerStore;
import com.msp.msg.topicrouter.TopicWildcardRouter;

import java.time.Clock;
import java.time.Duration;
import java.util.Map;

/**
 * Unified Facade for {@code starter-event-messaging} (Group G13 — Messaging, Event Sourcing, CQRS & Workflows).
 *
 * <p>Aggregates 5 zero-dependency Java 21 skills:
 * <ol>
 *   <li>CNCF CloudEvents v1.0 Codec ({@code com.msp.msg.cloudevents})</li>
 *   <li>AMQP/MQTT Topic Wildcard Router ({@code com.msp.msg.topicrouter})</li>
 *   <li>Declarative Finite State Machine Engine ({@code com.msp.msg.fsm})</li>
 *   <li>Parallel DAG Workflow Executor ({@code com.msp.msg.dagworkflow})</li>
 *   <li>TTL Idempotent Consumer Store ({@code com.msp.msg.idempotentconsumer})</li>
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
}
