# ☁️ starter-cloud-config

> **Cloud Native, Configuration, Feature Flags & Deployment Starter Bundle — Feature Flag Engine, Layered Dynamic Config, AWS ARN Parser/Builder, Kubernetes Resource Quantity Parser, and Kubernetes Label Selector Evaluator**

Zero-dependency Java 21 domain starter aggregating 15 single-purpose cloud-native, cluster membership, multi-tenant & deployment modules behind the unified `CloudConfigKit` facade.

## Included Modules (Batch 1 + Batch 2 + Batch 3)
### Batch 1
- `skill-cloud-feature-flag-engine` — Local feature flag evaluation engine with kill-switches, user/tenant allow & deny lists, attribute targeting rules, and deterministic SHA-256 percentage rollouts (`0..100%`)
- `skill-cloud-dynamic-config-layered` — Multi-layer priority configuration resolver (`DEFAULT < FILE < ENV < OVERRIDE`) with typed getters (`String`, `int`, `long`, `double`, `boolean`, `Duration`), provenance tracking, and fail-fast required key validation
- `skill-cloud-aws-arn-parser-builder` — Strict AWS ARN (`arn:partition:service:region:account-id:resource`) parser, validator, IAM wildcard matcher (`*`, `?`), and fluent builder
- `skill-cloud-k8s-resource-qty-parser` — Exact Kubernetes resource quantity parser & `BigDecimal`/`BigInteger` arithmetic (`500m`, `2`, `128Mi`, `2Gi`, `1.5G`, `1000Ki`), comparison, sum, and canonical formatting
- `skill-cloud-k8s-label-selector-eval` — Kubernetes label selector parser & evaluator supporting equality (`=`, `==`, `!=`) and set-based (`in`, `notin`, `exists`, `!exists`) requirements

### Batch 2
- `skill-cloud-gradual-rollout-hasher` — Deterministic Murmur3 / SHA-256 bucketing engine mapping `(experimentKey, userId)` to `[0, 10000)` (`0.01%` granularity) for monotonic gradual rollouts and multi-variant A/B/C splits
- `skill-cloud-kill-switch-registry` — Thread-safe global kill-switch registry with instant trip/reset, reason & actor audit metadata, TTL expiry with injectable `Clock`, and listener callbacks
- `skill-cloud-config-hot-reload-bus` — In-memory config snapshot diff (`ADDED`, `MODIFIED`, `REMOVED`) and key-prefix filtered hot-reload event bus
- `skill-cloud-config-schema-validator` — Fail-fast startup configuration schema validator (`STRING`, `INT`, `LONG`, `BOOLEAN`, `URL`, `DURATION`), numeric min/max bounds, allowed enum values, and full aggregated violation reports
- `skill-cloud-secret-placeholder-resolver` — Multi-source secret placeholder resolver (`${env:KEY}`, `${env:KEY:-default}`, `${file:/path}`, `${map:KEY}`) with cycle detection and `STRICT`/`LENIENT` modes

### Batch 3 (Service Discovery, Leader Election, SWIM Gossip & Multi-Tenancy)
- `skill-cloud-service-registry-inmem` — Heartbeat TTL service registry with tag/metadata filtering & lifecycle change listeners
- `skill-cloud-leader-election-lease` — CAS lease-based distributed leader election state machine with monotonic fencing tokens
- `skill-cloud-cluster-gossip-swim-lite` — SWIM cluster membership protocol core (`ALIVE`/`SUSPECT`/`DEAD`, incarnation refutation, gossip merge)
- `skill-cloud-tenant-context-resolver` — Priority-ordered multi-tenant resolver (Header / Subdomain / JWT claim) with `AutoCloseable` `ThreadLocal` scope
- `skill-cloud-tenant-quota-enforcer` — Per-tenant concurrent request permits, storage byte cap & UTC daily API quota enforcer

## Gradle Dependency
```groovy
dependencies {
    implementation 'com.msp:starter-cloud-config:2.0.0'
}
```

### JitPack
```groovy
repositories {
    maven { url 'https://jitpack.io' }
}

dependencies {
    implementation 'com.github.rlaguswls13.multi-skill-plugin:starter-cloud-config:2.0.0'
}
```

## Quick Start (`CloudConfigKit`)
```java
import com.msp.cloud.awsarn.AwsArn;
import com.msp.cloud.featureflag.AttributeCondition;
import com.msp.cloud.featureflag.EvaluationContext;
import com.msp.cloud.featureflag.FeatureFlagEngine;
import com.msp.cloud.featureflag.TargetingRule;
import com.msp.cloud.k8sqty.K8sQuantity;
import com.msp.cloud.layeredconfig.LayeredConfig;
import com.msp.starter.cloudconfig.CloudConfigKit;

import java.time.Duration;
import java.util.List;
import java.util.Map;

// 1. Local Feature Flag Evaluation (Kill-Switch, Targeting, Deterministic Rollout)
FeatureFlagEngine flags = CloudConfigKit.newFeatureFlagEngine();
flags.register(CloudConfigKit.flagBuilder("new-checkout")
        .allowTenant("vip-corp")
        .addRule(TargetingRule.allowWhen("pro-apac", List.of(
                AttributeCondition.equalsTo("plan", "pro"),
                AttributeCondition.startsWith("region", "ap-")
        )))
        .rolloutPercentage(20.0)
        .build());
boolean enabled = flags.isEnabled("new-checkout",
        CloudConfigKit.evalContext("user-42", "acme", Map.of("plan", "pro", "region", "ap-northeast-2")));

// 2. Layered Dynamic Configuration (DEFAULT < FILE < ENV < OVERRIDE)
LayeredConfig config = CloudConfigKit.configBuilder()
        .putDefaults(Map.of("http.timeout", "10s", "db.pool", "10"))
        .putFile(Map.of("http.timeout", "30s"))
        .putEnvWithPrefix(Map.of("APP_DB_POOL", "32"), "APP_")
        .build();
config.validateRequired("http.timeout", "db.pool");
Duration timeout = config.getDuration("http.timeout"); // PT30S (from FILE)

// 3. AWS ARN Strict Parser, Builder & Wildcard Matcher
AwsArn arn = CloudConfigKit.parseArn("arn:aws:s3:::prod-artifacts/releases/app.jar");
boolean allowed = CloudConfigKit.matchesArn("arn:aws:s3:::prod-artifacts/releases/*.jar", arn.toArnString());

// 4. Kubernetes Resource Quantity Parser & Exact Arithmetic
K8sQuantity totalCpu = CloudConfigKit.sumQuantities("500m", "1500m"); // 2000m -> "2"
K8sQuantity totalMem = CloudConfigKit.sumQuantities("512Mi", "512Mi"); // 1Gi

// 5. Kubernetes Label Selector Evaluation
boolean podMatches = CloudConfigKit.matchesLabels(
        "env in (prod, stage), tier!=frontend, canary, !deprecated",
        Map.of("env", "prod", "tier", "api", "canary", "true")); // true

// --- Batch 2 Skills ---

// 6. Gradual Rollout Hasher (0.01% granularity, Murmur3 / SHA-256)
var hasher = CloudConfigKit.newRolloutHasher(com.msp.cloud.rollout.HashAlgorithm.MURMUR3_32, "release-2026");
boolean inCanary = hasher.isInRollout("checkout-v3", "user-42", 12.5);
var variant = hasher.assignVariantByPercent("homepage-ab", "user-42",
        Map.of("control", 50.0, "variant-a", 25.0, "variant-b", 25.0));

// 7. Global Kill-Switch Registry with TTL & Audit Metadata
var killSwitches = CloudConfigKit.newKillSwitchRegistry();
killSwitches.trip("pg-payments", "Upstream 503 spike", "sre-alice", Duration.ofMinutes(15));
boolean blocked = killSwitches.isTripped("pg-payments"); // true

// 8. In-Memory Config Hot-Reload Bus with Prefix Subscribers
var bus = CloudConfigKit.newConfigHotReloadBus(Map.of("db.pool", "10", "cache.ttl", "60s"));
bus.subscribePrefix("db.", (diff, snapshot) -> System.out.println("DB config changed: " + diff.modified()));
bus.publish(Map.of("db.pool", "32", "cache.ttl", "60s"));

// 9. Fail-Fast Startup Config Schema Validator
var validator = CloudConfigKit.configSchemaBuilder()
        .requireInt("server.port", 1024, 65535)
        .requireUrl("api.endpoint")
        .requireDuration("http.timeout")
        .requireEnum("app.env", "dev", "stage", "prod")
        .build();
validator.validateOrThrow(Map.of(
        "server.port", "8080", "api.endpoint", "https://api.example.com",
        "http.timeout", "30s", "app.env", "prod"));

// 10. Multi-Source Secret Placeholder Resolver (${env:...}, ${file:...}, ${map:...})
var resolver = CloudConfigKit.secretResolverBuilder()
        .env(Map.of("DB_HOST", "pg-prod.internal"))
        .putMap("db.port", "5432")
        .build();
String dsn = resolver.resolve("jdbc:postgresql://${env:DB_HOST}:${map:db.port}/${env:DB_NAME:-orders}");
```

## Standalone JAR Extraction Guide
Each skill can also be built and dropped into any Java 21 project as a standalone zero-dependency `.jar`:
```powershell
.\gradlew.bat :modules:skill-cloud-feature-flag-engine:jar
.\gradlew.bat :modules:skill-cloud-dynamic-config-layered:jar
.\gradlew.bat :modules:skill-cloud-aws-arn-parser-builder:jar
.\gradlew.bat :modules:skill-cloud-k8s-resource-qty-parser:jar
.\gradlew.bat :modules:skill-cloud-k8s-label-selector-eval:jar
.\gradlew.bat :modules:skill-cloud-gradual-rollout-hasher:jar
.\gradlew.bat :modules:skill-cloud-kill-switch-registry:jar
.\gradlew.bat :modules:skill-cloud-config-hot-reload-bus:jar
.\gradlew.bat :modules:skill-cloud-config-schema-validator:jar
.\gradlew.bat :modules:skill-cloud-secret-placeholder-resolver:jar
```
Built JAR artifacts are placed under `modules/<skill-name>/build/libs/<skill-name>-2.0.0.jar`.

---

## Batch 4 Expansion (20 Modules Total)

| # | Module | Key Class | Capability |
|---|---|---|---|
| 16 | `skill-cloud-blue-green-traffic-router` | `BlueGreenTrafficRouter` | Atomic Blue/Green traffic router with switchover, rollback & preview override |
| 17 | `skill-cloud-dark-launch-mirror-gate` | `DarkLaunchMirrorGate` | Deterministic shadow/dark-launch traffic mirroring gate with error isolation |
| 18 | `skill-cloud-graceful-k8s-prestop` | `GracefulPreStopCoordinator` | Kubernetes PreStop readiness/drain lifecycle coordinator |
| 19 | `skill-cloud-pod-topology-zone-router` | `TopologyZoneRouter` | Kubernetes Topology-Aware zone-local endpoint router with fallback |
| 20 | `skill-cloud-s3-presigned-v4-signer` | `S3PresignedV4Signer` | Pure Java 21 AWS Signature V4 (HMAC-SHA256) S3 presigned URL signer |


---

## Batch 5 확장 모듈 (+5개 → 총 25모듈 통합)

| # | 모듈명 | 핵심 클래스 | 주요 기능 |
| :---: | --- | --- | --- |
| 21 | `skill-cloud-gcp-gcs-uri-parser` | `GcsUriParser` | GCP GCS (`gs://` / HTTPS) URI 파서 및 빌더 |
| 22 | `skill-cloud-docker-image-ref-parser` | `DockerImageRefParser` | OCI/Docker 이미지 참조(`registry/repo:tag@digest`) 정규화 파서 |
| 23 | `skill-cloud-helm-values-deep-merger` | `HelmValuesDeepMerger` | Helm `values.yaml` 계층적 딥 머지 및 null 키 삭제기 |
| 24 | `skill-cloud-terraform-hcl-kv-reader` | `HclTfvarsReader` | Terraform `.tfvars` / HCL 키-값·리스트·맵 경량 파서 |
| 25 | `skill-cloud-env-profile-activator` | `EnvProfileActivator` | 다중 프로파일(`!`, `&`, `|`) 활성화 표현식 평가기 |


## Batch 6 추가 모듈 (총 30개 모듈)
- `skill-cloud-di-lightweight-container`: 무리플렉션 경량 싱글톤/프로토타입 DI 컨테이너 (`CloudConfigKit.newDiContainer()`)
- `skill-cloud-plugin-spi-loader-guard`: 패키지 허용목록·API 버전·장애 격리 SPI 로더 가드 (`CloudConfigKit.newSpiLoaderGuard()`)
- `skill-cloud-module-lifecycle-graph`: DAG 위상 기동·역순 종료·자동 롤백 모듈 수명주기 그래프 (`CloudConfigKit.newModuleLifecycleGraph()`)
- `skill-cloud-circuit-config-reloader`: 검증·이력·롤백 지원 서킷브레이커 설정 핫 리로더 (`CloudConfigKit.newCircuitConfigReloader()`)
- `skill-cloud-rate-plan-tier-resolver`: 멀티테넌트 요금제·개별 오버라이드·엔드포인트 가중치 쿼터 리졸버 (`CloudConfigKit.newRatePlanTierResolver()`)

## Batch 7 Expansion (Modules #31–#35)
- `skill-cloud-maintenance-mode-gate`: `CloudConfigKit.newMaintenanceModeGate()` — 점검 모드 활성화·우회 IP/토큰 허용·503 응답 게이트
- `skill-cloud-readonly-degrade-switch`: `CloudConfigKit.newReadOnlyDegradeSwitch(clock)` — DB 장애 시 쓰기 차단·읽기 전용 디그레이드 스위치
- `skill-cloud-cost-unit-calculator`: `CloudConfigKit.estimateCloudCost(usage, rates)` — CPU/메모리/스토리지/트래픽 클라우드 원가 추정기
- `skill-cloud-autoscaler-hpa-simulator`: `CloudConfigKit.newHpaSimulator(policy, initial)` — 목표 사용률·쿨다운 반영 HPA 레플리카 시뮬레이터
- `skill-cloud-spot-interruption-handler`: `CloudConfigKit.newSpotInterruptionHandler()` — 스팟 인스턴스 종료 예고 체크포인트·드레인 핸들러

## Batch 8 Expansion (Modules #36–#40)
- `skill-cloud-backup-manifest-catalog`: `CloudConfigKit.newBackupManifestCatalog()` — 백업 스냅샷 메타데이터·체크섬·증분 복원 체인 카탈로그
- `skill-cloud-migration-lock-coordinator`: `CloudConfigKit.newMigrationLockCoordinator(clock)` — 다중 인스턴스 스키마 마이그레이션 단일 실행 리스 락 가드
- `skill-cloud-version-skew-detector`: `CloudConfigKit.newVersionSkewDetector(min, rec)` — 클라이언트-서버 최소 API 버전 호환성·강제 업데이트 감지기
- `skill-cloud-deprecation-sunset-tracker`: `CloudConfigKit.newDeprecationSunsetTracker(clock)` — 폐기 예정 API 호출 통계 및 RFC 8594 Sunset 경고 헤더 생성기
- `skill-cloud-webhook-event-catalog`: `CloudConfigKit.newWebhookEventCatalog()` — 구독 가능한 웹훅 이벤트 스키마·와일드카드 필터·전송 정책 레지스트리

## Batch 9 Expansion (Modules #41–#45)
- `skill-cloud-audit-export-compliance`: `CloudConfigKit.exportComplianceSnapshot(...)` — SOC2/ISO27001 설정·권한 스냅샷 및 SHA-256 무결성 익스포터
- `skill-cloud-ip-allowlist-sync-store`: `CloudConfigKit.newIpAllowlistSyncStore()` — Atomic-Swap IPv4 CIDR 허용목록 동기화 저장소
- `skill-cloud-region-failover-planner`: `CloudConfigKit.evaluateRegionFailover(...)` — 헬스 스코어·RPO 기반 Primary↔DR 자동 리전 페일오버 판정기
- `skill-cloud-cache-warmup-orchestrator`: `CloudConfigKit.newCacheWarmupOrchestrator(ratio)` — 기동 시 핫키 병렬 캐시 워밍업 및 Readiness 게이트
- `skill-cloud-batch-job-checkpoint-store`: `CloudConfigKit.newBatchJobCheckpointStore(clock)` — 재시작 가능한 배치 작업 단조 증가 오프셋 체크포인트 저장소

## Batch 10 Expansion (Modules #46–#50 — 50 Modules Complete)
- `skill-cloud-distributed-cron-elector`: `CloudConfigKit.newDistributedCronSlotElector()` — 슬롯당 단일 노드 실행 분산 크론 선출기
- `skill-cloud-secret-rotation-dual-key`: `CloudConfigKit.newDualKeySecretRotation(key)` — 무중단 이중 키 시크릿 로테이션(상수시간 비교) 매니저
- `skill-cloud-build-info-git-metadata`: `CloudConfigKit.buildInfo(...)` — 불변 빌드/Git 릴리스 메타데이터 Properties 코덱
- `skill-cloud-banner-startup-printer`: `CloudConfigKit.renderStartupBanner(...)` — 프레임 ASCII 기동 배너 렌더러
- `skill-cloud-release-checklist-auditor`: `CloudConfigKit.auditReleaseChecklist(items)` — Go/No-Go 릴리스 체크리스트 자동 판정기
