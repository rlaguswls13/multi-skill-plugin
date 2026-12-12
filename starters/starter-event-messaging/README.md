# 📨 starter-event-messaging

> **Messaging, Event Sourcing, CQRS & Workflows Starter Bundle — CloudEvents v1.0 Codec, Topic Wildcard Router, Declarative FSM Engine, Parallel DAG Workflow Executor, Idempotent Consumer Store, Append-Only Event Store, Aggregate Snapshot Manager, Projection Checkpoint Runner, CQRS Command Bus Pipeline, and Cacheable CQRS Query Bus**

Zero-dependency Java 21 domain starter aggregating 10 single-purpose event-driven architecture (EDA), Event Sourcing, CQRS, and workflow modules behind the unified `EventMessagingKit` facade.

## Included Modules

### Batch 1 — EDA & Workflow Primitives
- `skill-msg-cloudevents-v1-codec` — CNCF CloudEvents v1.0 envelope record (`id`, `source`, `specversion`, `type`, `datacontenttype`, `subject`, `time`, `data`, extensions), structured-mode JSON codec, and HTTP binary-mode `ce-*` header mapper
- `skill-msg-topic-wildcard-router` — AMQP/MQTT style hierarchical topic wildcard router supporting `*` (single segment) and `#` (zero or more segments) subscriptions with thread-safe handler dispatch
- `skill-msg-state-machine-fsm-engine` — Declarative finite state machine (FSM) engine with typed states/events, guard predicates, `onExit`/`onEntry`/transition actions, and transition audit log
- `skill-msg-dag-workflow-executor` — Dependency DAG workflow executor with Kahn topological cycle detection, parallel Virtual Thread level execution, and downstream failure propagation
- `skill-msg-idempotent-consumer-store` — Thread-safe TTL idempotent message consumer store with injectable `Clock`, atomic `tryProcess`, failure rollback, and duplicate metrics

### Batch 2 — Event Sourcing & CQRS Primitives
- `skill-msg-event-store-append-only` — Thread-safe optimistic-concurrency append-only event store with per-stream versioning, global sequence ordering, and `OptimisticConcurrencyException` conflict detection
- `skill-msg-aggregate-snapshot-manager` — Aggregate snapshot store with `shouldSnapshot(current, last, interval)` policy, point-in-time `loadAtOrBefore(aggregateId, version)`, and automatic/manual last-N retention
- `skill-msg-projection-checkpoint-runner` — Resumable CQRS projection runner persisting last processed global sequence per projection name, supporting incremental `catchUp` and full `resetAndReplay`
- `skill-msg-cqrs-command-bus-pipeline` — Typed CQRS Command Bus with onion-style composable middlewares (validation, logging, timing, error handling) and handler registration
- `skill-msg-cqrs-query-bus-cacheable` — Typed CQRS Query Bus with per-query-type TTL result caching, injectable `Clock`, selective/type/global invalidation, and hit/miss metrics

## Gradle Dependency
```groovy
dependencies {
    implementation 'com.msp:starter-event-messaging:2.0.0'
}
```

### JitPack
```groovy
repositories {
    maven { url 'https://jitpack.io' }
}

dependencies {
    implementation 'com.github.rlaguswls13.multi-skill-plugin:starter-event-messaging:2.0.0'
}
```

## Quick Start (`EventMessagingKit`)
```java
import com.msp.msg.cloudevents.CloudEvent;
import com.msp.msg.dagworkflow.DagWorkflow;
import com.msp.msg.dagworkflow.WorkflowResults.WorkflowResult;
import com.msp.msg.fsm.StateMachine;
import com.msp.msg.idempotentconsumer.IdempotentConsumerStore;
import com.msp.msg.topicrouter.TopicWildcardRouter;
import com.msp.starter.eventmsg.EventMessagingKit;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;

// 1. CNCF CloudEvents v1.0 Codec (Structured JSON & HTTP Binary ce-* Headers)
CloudEvent event = EventMessagingKit.cloudEventBuilder()
        .id("evt-1001")
        .source("/orders/service")
        .type("com.acme.order.created")
        .datacontenttype("application/json")
        .subject("ORD-42")
        .time(Instant.now())
        .extension("tenantid", "acme-kr")
        .data("{\"orderId\":\"ORD-42\",\"amount\":15000}")
        .build();
String json = EventMessagingKit.toCloudEventJson(event);
CloudEvent parsed = EventMessagingKit.fromCloudEventJson(json);
Map<String, String> ceHeaders = EventMessagingKit.toCloudEventHeaders(event);

// 2. Topic Wildcard Router (* = 1 segment, # = 0+ segments)
TopicWildcardRouter<CloudEvent> router = EventMessagingKit.newTopicRouter();
router.subscribe("orders.*.created", msg -> System.out.println("Order created: " + msg.payload().subject()));
router.subscribe("orders.#", msg -> System.out.println("Audit topic: " + msg.topic()));
router.publish("orders.kr.created", parsed);

// 3. Declarative Finite State Machine (FSM) with Guards & Audit Log
enum State { CREATED, PAID, SHIPPED }
enum Event { PAY, SHIP }
StateMachine<State, Event, Integer> fsm = EventMessagingKit.<State, Event, Integer>stateMachineBuilder(State.CREATED)
        .transition(State.CREATED, Event.PAY, State.PAID, amount -> amount != null && amount > 0, null)
        .transition(State.PAID, Event.SHIP, State.SHIPPED)
        .build();
fsm.fire(Event.PAY, 15000); // transitioned=true, currentState=PAID

// 4. Parallel DAG Workflow Executor (Kahn Cycle Check + Virtual Threads)
DagWorkflow dag = EventMessagingKit.dagWorkflowBuilder()
        .task("fetchOrder", ctx -> 100)
        .task("calcTax", ctx -> ctx.get("fetchOrder", Integer.class) * 0.1, "fetchOrder")
        .task("calcShipping", ctx -> 15.0, "fetchOrder")
        .task("total", ctx -> ctx.get("fetchOrder", Integer.class)
                + ctx.get("calcTax", Double.class)
                + ctx.get("calcShipping", Double.class), "calcTax", "calcShipping")
        .build();
WorkflowResult wfResult = dag.execute(); // levels: [[fetchOrder], [calcTax, calcShipping], [total]]

// 5. Idempotent Consumer Store (TTL + Duplicate Metrics)
IdempotentConsumerStore store = EventMessagingKit.newIdempotentStore(Duration.ofMinutes(10));
boolean first = store.tryProcess("evt-1001", () -> System.out.println("Processed once")); // true
boolean second = store.tryProcess("evt-1001", () -> System.out.println("Skipped"));       // false
long duplicates = store.metrics().duplicateCount(); // 1
```

### Batch 2 — Event Sourcing & CQRS (`EventMessagingKit`)
```java
import com.msp.msg.commandbus.Command;
import com.msp.msg.commandbus.CommandBus;
import com.msp.msg.commandbus.CommandMiddlewares;
import com.msp.msg.eventstore.AppendOnlyEventStore;
import com.msp.msg.eventstore.EventData;
import com.msp.msg.projection.ProjectionCheckpointRunner;
import com.msp.msg.querybus.CacheableQueryBus;
import com.msp.msg.querybus.Query;
import com.msp.msg.snapshot.AggregateSnapshotManager;
import com.msp.starter.eventmsg.EventMessagingKit;

import java.time.Duration;
import java.util.List;

// 6. Optimistic-Concurrency Append-Only Event Store
AppendOnlyEventStore eventStore = EventMessagingKit.newEventStore();
eventStore.append("acc-100", 0, List.of(
        EventData.of("AccountOpened", "0"),
        EventData.of("Deposited", "500")
));

// 7. Aggregate Snapshot Manager (Interval Policy + Point-in-Time Load + Last-N Retention)
AggregateSnapshotManager<Long> snapshots = EventMessagingKit.newSnapshotManager(3);
if (EventMessagingKit.shouldSnapshot(10, 0, 10)) {
    snapshots.save("acc-100", 10, 5000L);
}
long stateAtOrBefore15 = snapshots.loadAtOrBefore("acc-100", 15).orElseThrow().state();

// 8. Resumable Projection Checkpoint Runner (Incremental Catch-up & Reset/Replay)
ProjectionCheckpointRunner runner = EventMessagingKit.newProjectionRunner(50);
runner.catchUp("account-balance-view", EventMessagingKit.asProjectionSource(eventStore),
        evt -> System.out.println("Projected #" + evt.globalSequence() + ": " + evt.eventType()));

// 9. Typed CQRS Command Bus Pipeline (Validation + Logging + Timing + Error Handling)
record Deposit(String accountId, long amount) implements Command<Long> {}
CommandBus commandBus = EventMessagingKit.newCommandBus()
        .use(CommandMiddlewares.logging(System.out::println))
        .use(CommandMiddlewares.validation(Deposit.class, c -> c.amount() > 0, "amount must be positive"))
        .register(Deposit.class, c -> c.amount());
long deposited = commandBus.dispatch(new Deposit("acc-100", 500L));

// 10. Cacheable CQRS Query Bus (Per-Query TTL + Invalidation + Hit/Miss Stats)
record GetBalance(String accountId) implements Query<Long> {}
CacheableQueryBus queryBus = EventMessagingKit.newQueryBus()
        .register(GetBalance.class, q -> 5000L, Duration.ofSeconds(30));
long bal1 = queryBus.ask(new GetBalance("acc-100")); // miss
long bal2 = queryBus.ask(new GetBalance("acc-100")); // cache hit
double hitRate = queryBus.stats().hitRate();         // 0.5
```

## Standalone JAR Extraction Guide
Each skill can also be built and dropped into any Java 21 project as a standalone zero-dependency `.jar`:
```powershell
.\gradlew.bat :modules:skill-msg-cloudevents-v1-codec:jar
.\gradlew.bat :modules:skill-msg-topic-wildcard-router:jar
.\gradlew.bat :modules:skill-msg-state-machine-fsm-engine:jar
.\gradlew.bat :modules:skill-msg-dag-workflow-executor:jar
.\gradlew.bat :modules:skill-msg-idempotent-consumer-store:jar
.\gradlew.bat :modules:skill-msg-event-store-append-only:jar
.\gradlew.bat :modules:skill-msg-aggregate-snapshot-manager:jar
.\gradlew.bat :modules:skill-msg-projection-checkpoint-runner:jar
.\gradlew.bat :modules:skill-msg-cqrs-command-bus-pipeline:jar
.\gradlew.bat :modules:skill-msg-cqrs-query-bus-cacheable:jar
```
Built JAR artifacts are placed under `modules/<skill-name>/build/libs/<skill-name>-2.0.0.jar`.
