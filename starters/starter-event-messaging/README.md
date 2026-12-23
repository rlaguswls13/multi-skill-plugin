# 📨 starter-event-messaging

> **Messaging, Event Sourcing, CQRS, EIP & Workflows Starter Bundle (15 Modules) — CloudEvents v1.0 Codec, Topic Wildcard Router, Declarative FSM Engine, Parallel DAG Workflow Executor, Idempotent Consumer Store, Append-Only Event Store, Aggregate Snapshot Manager, Projection Checkpoint Runner, CQRS Command Bus Pipeline, Cacheable CQRS Query Bus, Domain Event Upcaster Chain, Dead-Letter Reprocessor, Content-Based Message Router, Message Splitter & Aggregator, and Ordered Stream Resequencer**

Zero-dependency Java 21 domain starter aggregating 15 single-purpose event-driven architecture (EDA), Event Sourcing, CQRS, Enterprise Integration Patterns (EIP), and workflow modules behind the unified `EventMessagingKit` facade.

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

### Batch 3 — Schema Evolution & Enterprise Integration Patterns (EIP)
- `skill-msg-domain-event-upcaster-chain` — Sequential domain event schema upcaster chain (`v1 -> v2 -> v3`) supporting 1-to-1 evolution, 1-to-N splitting, 1-to-0 dropping, and build-time cycle/gap validation
- `skill-msg-dead-letter-reprocessor` — Dead-letter queue (DLQ) failure reason classifier, composable filter (category/topic/reason/age/retryCount), and delayed replay orchestrator with exponential backoff, max-retry guard, and injectable `Clock`
- `skill-msg-content-based-message-router` — Dynamic priority-ordered predicate router on message headers & payload fields supporting `FIRST_MATCH` and `ALL_MATCH` multicast modes with default/dead-letter fallback channels
- `skill-msg-message-splitter-aggregator` — Batch message splitter (`correlationId`, `sequenceNumber`, `totalCount`) and out-of-order chunk aggregator with duplicate guard and partial/discard timeout policy
- `skill-msg-resequencer-ordered-stream` — Per-stream out-of-order sequence resequencer buffer emitting contiguous runs as soon as gaps close, with duplicate guard, max-buffer overflow eviction, and gap-timeout eviction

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

### Batch 3 — Schema Evolution & Enterprise Integration Patterns (`EventMessagingKit`)
```java
import com.msp.msg.cbr.ContentBasedMessageRouter;
import com.msp.msg.cbr.MessagePredicates;
import com.msp.msg.cbr.RoutingMode;
import com.msp.msg.dlq.DeadLetterReprocessor;
import com.msp.msg.dlq.FailureCategory;
import com.msp.msg.resequencer.StreamResequencer;
import com.msp.msg.splitter.MessageAggregator;
import com.msp.msg.splitter.MessageChunk;
import com.msp.msg.upcaster.EventUpcasterChain;
import com.msp.msg.upcaster.VersionedEvent;
import com.msp.starter.eventmsg.EventMessagingKit;

import java.time.Duration;
import java.util.List;

// 11. Domain Event Upcaster Chain (v1 -> v2 -> v3, 1-to-1 / 1-to-N / 1-to-0)
EventUpcasterChain upcasters = EventMessagingKit.upcasterChainBuilder()
        .registerOneToOne("OrderCreated", 1, 2, e -> e.withVersion(2, e.payload() + ",currency=KRW"))
        .registerOneToOne("OrderCreated", 2, 3, e -> e.withVersion(3, e.payload() + ",taxIncluded=true"))
        .registerDrop("LegacyDebugPing", 1, 2)
        .build();
List<VersionedEvent> latest = upcasters.upcast(VersionedEvent.of("OrderCreated", 1, "amount=15000"));

// 12. Dead-Letter Queue Reprocessor (Classify -> Filter -> Delayed Replay)
DeadLetterReprocessor dlq = EventMessagingKit.deadLetterReprocessorBuilder()
        .maxRetries(3)
        .baseDelay(Duration.ofSeconds(10))
        .exponentialBackoff(true)
        .build();
dlq.enqueue("msg-404", "orders.created", "{\"orderId\":42}", "Read timed out after 5000ms");
dlq.replay(
        EventMessagingKit.dlqFilterBuilder().category(FailureCategory.TIMEOUT).build(),
        msg -> true // replay handler
);

// 13. Content-Based Message Router (Priority Predicates + FIRST_MATCH / ALL_MATCH + Fallback)
ContentBasedMessageRouter cbr = EventMessagingKit.contentBasedRouterBuilder()
        .mode(RoutingMode.ALL_MATCH)
        .rule("vip", 1, "orders.vip", MessagePredicates.payloadGreaterThan("amount", 100_000))
        .rule("kr-audit", 10, "orders.audit", MessagePredicates.headerEquals("region", "KR"))
        .defaultChannel("orders.default")
        .channel("orders.vip", m -> System.out.println("VIP: " + m.messageId()))
        .build();
cbr.route(EventMessagingKit.routableMessageBuilder("m-1").header("region", "KR").field("amount", 250_000).build());

// 14. Message Splitter & Correlation-ID Aggregator (Out-of-Order Reassembly + Timeout)
List<MessageChunk<String>> chunks = EventMessagingKit.splitBatch("corr-100", List.of("a", "b", "c", "d", "e"), 2);
MessageAggregator<String> aggregator = EventMessagingKit.<String>messageAggregatorBuilder()
        .timeout(Duration.ofMinutes(1))
        .emitPartialOnTimeout(true)
        .build();
aggregator.accept(chunks.get(2));
aggregator.accept(chunks.get(0));
var completed = aggregator.accept(chunks.get(1)); // COMPLETED with ["a", "b", "c", "d", "e"]

// 15. Ordered Stream Resequencer (Out-of-Order Buffering + Contiguous Emission)
StreamResequencer<String> resequencer = EventMessagingKit.<String>streamResequencerBuilder()
        .maxBufferSizePerStream(512)
        .gapTimeout(Duration.ofSeconds(30))
        .build();
resequencer.offer("order-stream-1", 3, "shipped");
resequencer.offer("order-stream-1", 2, "paid");
var emitted = resequencer.offer("order-stream-1", 1, "created").emitted(); // [created, paid, shipped]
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
.\gradlew.bat :modules:skill-msg-domain-event-upcaster-chain:jar
.\gradlew.bat :modules:skill-msg-dead-letter-reprocessor:jar
.\gradlew.bat :modules:skill-msg-content-based-message-router:jar
.\gradlew.bat :modules:skill-msg-message-splitter-aggregator:jar
.\gradlew.bat :modules:skill-msg-resequencer-ordered-stream:jar
```
Built JAR artifacts are placed under `modules/<skill-name>/build/libs/<skill-name>-2.0.0.jar`.

---

## Batch 4 Expansion (20 Modules Total)

| # | Module | Key Class | Capability |
|---|---|---|---|
| 16 | `skill-msg-claim-check-payload-store` | `ClaimCheckPayloadStore` | EIP Claim-Check payload offloading with SHA-256 integrity & TTL |
| 17 | `skill-msg-competing-consumers-pool` | `CompetingConsumersPool` | Multi-worker competing consumers pool with retries & dead-letter capture |
| 18 | `skill-msg-partition-key-hash-assigner` | `PartitionKeyHashAssigner` | Deterministic Kafka-compatible Murmur2 partition key assigner & pinning |
| 19 | `skill-msg-consumer-group-rebalancer` | `ConsumerGroupRebalancer` | Range, Round-Robin, and Cooperative Sticky partition rebalancer |
| 20 | `skill-msg-transactional-inbox-poller` | `TransactionalInboxPoller` | Idempotent transactional inbox ingestion, batch polling, and retry backoff |


---

## Batch 5 확장 모듈 (+5개 → 총 25모듈 통합)

| # | 모듈명 | 핵심 클래스 | 주요 기능 |
| :---: | --- | --- | --- |
| 21 | `skill-msg-hierarchical-statechart` | `HierarchicalStatechart` | 부모-자식 상태 상속 전이 계층적 상태 차트 엔진 |
| 22 | `skill-msg-saga-choreography-tracker` | `SagaChoreographyTracker` | 이벤트 기반 분산 Saga Choreography 상태·타임아웃 추적기 |
| 23 | `skill-msg-approval-workflow-chain` | `ApprovalWorkflowChain` | 다단계 정족수(M-of-N) 결재 승인 워크플로우 엔진 |
| 24 | `skill-msg-long-running-process-manager` | `ProcessManagerEngine` | 코릴레이션 ID 기반 장기 실행 프로세스 매니저(EIP) |
| 25 | `skill-msg-delay-queue-tiered-scheduler` | `TieredDelayScheduler` | 다단계 지연 티어 기반 지연 메시지 스케줄러 |


## Batch 6 추가 모듈 (총 30개 모듈)
- `skill-msg-priority-topic-dispatcher`: 토픽별 우선순위·FIFO 타이브레이킹 메시지 디스패처 (`EventMessagingKit.newPriorityTopicDispatcher()`)
- `skill-msg-broadcast-fanout-hub`: 구독자 장애 격리 인메모리 브로드캐스트 팬아웃 허브 (`EventMessagingKit.newBroadcastFanoutHub()`)
- `skill-msg-request-reply-correlator`: 비동기 상관 ID(`CompletableFuture`) 요청-응답 매칭·타임아웃 관리기 (`EventMessagingKit.newRequestReplyCorrelator()`)
- `skill-msg-schema-envelope-registry`: 버전별 메시지 스키마 하위 호환성 검사·봉투 래핑 레지스트리 (`EventMessagingKit.newSchemaEnvelopeRegistry()`)
- `skill-msg-poison-pill-quarantine`: 반복 실패 독극물 메시지 자동 격리 및 해제 금고 (`EventMessagingKit.newPoisonPillQuarantine()`)

## Batch 7 Expansion (Modules #31–#35)
- `skill-msg-event-sourcing-audit-diff`: `EventMessagingKit.diffEventSourcingVersions(...)` — 이벤트 리플레이 기반 특정 시점 상태 비교기
- `skill-msg-out-of-order-dedup-window`: `EventMessagingKit.newOutOfOrderDedupWindow(lateness)` — 시간 윈도우 순서 역전·중복 이벤트 정규화 필터
- `skill-msg-batch-ack-offset-tracker`: `EventMessagingKit.newBatchAckOffsetTracker(offset)` — 비동기 병렬 처리 연속 완료 오프셋(High-Watermark) 커미터
- `skill-msg-webhook-delivery-queue`: `EventMessagingKit.newWebhookDeliveryQueue(...)` — 웹훅 발송 큐·지수백오프·엔드포인트 자동 비활성화 관리기
- `skill-msg-notification-channel-router`: `EventMessagingKit.routeNotificationChannels(...)` — 사용자 선호도·방해금지(DND) 기반 멀티채널 알림 라우터


## Batch 8 Expansion (Modules #36–#40)
- `skill-msg-notification-digest-batcher`: `EventMessagingKit.newNotificationDigestBatcher(...)` — 단기간 다중 알림 요약 다이제스트 배처
- `skill-msg-sse-topic-multiplexer`: `EventMessagingKit.newSseTopicMultiplexer()` — 다중 클라이언트 토픽별 SSE 구독·하트비트 멀티플렉서
- `skill-msg-pub-sub-backpressure-broker`: `EventMessagingKit.newBackpressureBroker()` — 구독자별 유계 큐·드롭 정책 인메모리 브로커
- `skill-msg-event-time-joiner`: `EventMessagingKit.newEventTimeJoiner(...)` — 두 이벤트 스트림 시간 윈도우 조인 엔진
- `skill-msg-cep-sequence-pattern-matcher`: `EventMessagingKit.newCepSequenceMatcher(...)` — 복합 이벤트 처리(CEP) `A→!C→B` 시간 패턴 감지기

## Batch 9 Expansion (Modules #41–#45)
- `skill-msg-change-feed-cursor-streamer`: `EventMessagingKit.newChangeFeedStreamer()` — 커서 기반 증분 Change Feed 스트리머
- `skill-msg-command-dedup-idempotency`: `EventMessagingKit.newCommandIdempotencyDedup(...)` — 커맨드 페이로드 해시 중복 실행 방지·결과 캐시
- `skill-msg-retry-header-propagator`: `EventMessagingKit.recordRetryFailureHeaders(...)` — 재시도 횟수·최초 실패 시각·근본 에러 헤더 전파기
- `skill-msg-envelope-hmac-integrity`: `EventMessagingKit.newEnvelopeHmacIntegrity(key)` — 메시지 봉투 HMAC-SHA256 무결성 서명·검증기
- `skill-msg-tenant-isolated-event-bus`: `EventMessagingKit.newTenantIsolatedEventBus(quota)` — 멀티테넌트 격리·쿼터 적용 이벤트 버스

## Batch 10 Expansion (Modules #46–#50 — 50 Modules Complete)
- `skill-msg-workflow-dsl-yaml-loader`: `EventMessagingKit.parseWorkflowYaml(yaml)` — 경량 YAML 워크플로우 DSL 로더·DAG 검증기
- `skill-msg-job-queue-visibility-timeout`: `EventMessagingKit.newVisibilityTimeoutQueue(clock, timeout, maxReceive)` — Visibility Timeout·DLQ 잡 큐
- `skill-msg-cron-event-trigger-bridge`: `EventMessagingKit.newCronEventTriggerBridge()` — 슬롯 중복 방지 주기 이벤트 트리거 브리지
- `skill-msg-event-replay-rate-controller`: `EventMessagingKit.newReplayRateController(maxPerSec)` — 초당 이벤트 리플레이 속도 제어기
- `skill-msg-dead-letter-alert-summarizer`: `EventMessagingKit.summarizeDeadLetters(items, maxGroups)` — DLQ 에러 그룹핑·Markdown 요약기
