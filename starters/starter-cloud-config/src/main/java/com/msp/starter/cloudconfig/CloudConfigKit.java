package com.msp.starter.cloudconfig;

import com.msp.cloud.awsarn.AwsArn;
import com.msp.cloud.awsarn.AwsArnMatcher;
import com.msp.cloud.configbus.ConfigHotReloadBus;
import com.msp.cloud.configschema.ConfigSchemaValidator;
import com.msp.cloud.featureflag.EvaluationContext;
import com.msp.cloud.featureflag.FeatureFlag;
import com.msp.cloud.featureflag.FeatureFlagEngine;
import com.msp.cloud.k8sqty.K8sQuantity;
import com.msp.cloud.k8sselector.LabelSelector;
import com.msp.cloud.killswitch.KillSwitchRegistry;
import com.msp.cloud.layeredconfig.LayeredConfig;
import com.msp.cloud.leaderelection.LeaderElectionManager;
import com.msp.cloud.rollout.GradualRolloutHasher;
import com.msp.cloud.rollout.HashAlgorithm;
import com.msp.cloud.secretresolver.SecretPlaceholderResolver;
import com.msp.cloud.serviceregistry.InMemoryServiceRegistry;
import com.msp.cloud.swim.SwimClusterMembership;
import com.msp.cloud.tenantcontext.TenantContextResolver;
import com.msp.cloud.bluegreen.BlueGreenTrafficRouter;
import com.msp.cloud.darklaunch.DarkLaunchMirrorGate;
import com.msp.cloud.prestop.GracefulPreStopCoordinator;
import com.msp.cloud.s3sigv4.S3PresignedV4Signer;
import com.msp.cloud.tenantquota.TenantQuotaEnforcer;
import com.msp.cloud.zonerouter.TopologyZoneRouter;

import java.time.Clock;
import java.time.Duration;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.BiPredicate;
import java.util.function.Function;

/**
 * Unified Facade Kit for {@code starter-cloud-config} (Group G20 — Cloud Native,
 * Configuration, Feature Flags &amp; Deployment).
 *
 * <p>Aggregates 10 zero-dependency Java 21 single-skill modules:
 * <ul>
 *   <li>{@code skill-cloud-feature-flag-engine} — Local feature flags with kill-switches, allow/deny lists, targeting rules &amp; SHA-256 rollouts</li>
 *   <li>{@code skill-cloud-dynamic-config-layered} — Multi-layer config resolver ({@code DEFAULT < FILE < ENV < OVERRIDE}) with provenance &amp; fail-fast validation</li>
 *   <li>{@code skill-cloud-aws-arn-parser-builder} — Strict AWS ARN parser, validator, wildcard matcher &amp; fluent builder</li>
 *   <li>{@code skill-cloud-k8s-resource-qty-parser} — Exact Kubernetes CPU/Memory quantity parser, arithmetic &amp; canonical formatting</li>
 *   <li>{@code skill-cloud-k8s-label-selector-eval} — Kubernetes equality &amp; set-based label selector parser &amp; evaluator</li>
 *   <li>{@code skill-cloud-gradual-rollout-hasher} — Deterministic Murmur3/SHA-256 {@code [0, 10000)} bucketing for gradual rollouts &amp; A/B/C splits</li>
 *   <li>{@code skill-cloud-kill-switch-registry} — Thread-safe global kill-switch registry with audit metadata, TTL expiry &amp; listeners</li>
 *   <li>{@code skill-cloud-config-hot-reload-bus} — In-memory config snapshot diff &amp; prefix-filtered hot-reload event bus</li>
 *   <li>{@code skill-cloud-config-schema-validator} — Fail-fast startup config schema validator collecting all violations in one report</li>
 *   <li>{@code skill-cloud-secret-placeholder-resolver} — Multi-source secret placeholder resolver ({@code env}, {@code file}, {@code map}) with cycle detection</li>
 * </ul>
 */
public final class CloudConfigKit {

    private CloudConfigKit() {
    }

    // -------------------------------------------------------------------------
    // 1. Feature Flag Engine
    // -------------------------------------------------------------------------

    public static FeatureFlagEngine newFeatureFlagEngine() {
        return new FeatureFlagEngine();
    }

    public static FeatureFlagEngine newFeatureFlagEngine(Collection<FeatureFlag> flags) {
        return new FeatureFlagEngine(flags);
    }

    public static FeatureFlag.Builder flagBuilder(String flagKey) {
        return FeatureFlag.builder(flagKey);
    }

    public static EvaluationContext evalContext(String userId, String tenantId, Map<String, String> attributes) {
        return EvaluationContext.of(userId, tenantId, attributes);
    }

    public static double computeRolloutBucket(String salt, String flagKey, String subjectId) {
        return FeatureFlagEngine.computeBucket(salt, flagKey, subjectId);
    }

    // -------------------------------------------------------------------------
    // 2. Layered Dynamic Config
    // -------------------------------------------------------------------------

    public static LayeredConfig.Builder configBuilder() {
        return LayeredConfig.builder();
    }

    public static Duration parseConfigDuration(String rawDuration) {
        return LayeredConfig.parseDuration(rawDuration);
    }

    // -------------------------------------------------------------------------
    // 3. AWS ARN Parser, Validator, Matcher & Builder
    // -------------------------------------------------------------------------

    public static AwsArn parseArn(String arn) {
        return AwsArn.parse(arn);
    }

    public static boolean isValidArn(String arn) {
        return AwsArn.isValid(arn);
    }

    public static AwsArn.Builder arnBuilder() {
        return AwsArn.builder();
    }

    public static boolean matchesArn(String arnWildcardPattern, String candidateArn) {
        return AwsArnMatcher.matches(arnWildcardPattern, candidateArn);
    }

    // -------------------------------------------------------------------------
    // 4. Kubernetes Resource Quantity Parser & Arithmetic
    // -------------------------------------------------------------------------

    public static K8sQuantity parseQuantity(String quantity) {
        return K8sQuantity.parse(quantity);
    }

    public static K8sQuantity sumQuantities(String... quantities) {
        List<K8sQuantity> parsed = Arrays.stream(quantities)
                .map(K8sQuantity::parse)
                .toList();
        return K8sQuantity.sum(parsed);
    }

    public static int compareQuantities(String a, String b) {
        return K8sQuantity.parse(a).compareTo(K8sQuantity.parse(b));
    }

    public static K8sQuantity quantityOfMillicores(long millicores) {
        return K8sQuantity.ofMillicores(millicores);
    }

    public static K8sQuantity quantityOfBytes(long bytes) {
        return K8sQuantity.ofBytes(bytes);
    }

    // -------------------------------------------------------------------------
    // 5. Kubernetes Label Selector Parser & Evaluator
    // -------------------------------------------------------------------------

    public static LabelSelector parseLabelSelector(String expression) {
        return LabelSelector.parse(expression);
    }

    public static boolean matchesLabels(String selectorExpression, Map<String, String> labels) {
        return LabelSelector.parse(selectorExpression).matches(labels);
    }

    // -------------------------------------------------------------------------
    // 6. Gradual Rollout Hasher (Batch 2)
    // -------------------------------------------------------------------------

    public static GradualRolloutHasher newRolloutHasher() {
        return GradualRolloutHasher.sha256();
    }

    public static GradualRolloutHasher newRolloutHasher(HashAlgorithm algorithm) {
        return GradualRolloutHasher.of(algorithm);
    }

    public static GradualRolloutHasher newRolloutHasher(HashAlgorithm algorithm, String salt) {
        return GradualRolloutHasher.of(algorithm, salt);
    }

    // -------------------------------------------------------------------------
    // 7. Kill-Switch Registry (Batch 2)
    // -------------------------------------------------------------------------

    public static KillSwitchRegistry newKillSwitchRegistry() {
        return new KillSwitchRegistry();
    }

    public static KillSwitchRegistry newKillSwitchRegistry(Clock clock) {
        return new KillSwitchRegistry(clock);
    }

    // -------------------------------------------------------------------------
    // 8. Config Hot-Reload Bus (Batch 2)
    // -------------------------------------------------------------------------

    public static ConfigHotReloadBus newConfigHotReloadBus() {
        return new ConfigHotReloadBus();
    }

    public static ConfigHotReloadBus newConfigHotReloadBus(Map<String, String> initialSnapshot) {
        return new ConfigHotReloadBus(initialSnapshot);
    }

    // -------------------------------------------------------------------------
    // 9. Config Schema Validator (Batch 2)
    // -------------------------------------------------------------------------

    public static ConfigSchemaValidator.Builder configSchemaBuilder() {
        return ConfigSchemaValidator.builder();
    }

    // -------------------------------------------------------------------------
    // 10. Secret Placeholder Resolver (Batch 2)
    // -------------------------------------------------------------------------

    public static SecretPlaceholderResolver.Builder secretResolverBuilder() {
        return SecretPlaceholderResolver.builder();
    }

    // -------------------------------------------------------------------------
    // 11. In-Memory Service Registry (Batch 3)
    // -------------------------------------------------------------------------

    public static InMemoryServiceRegistry newServiceRegistry() {
        return new InMemoryServiceRegistry();
    }

    public static InMemoryServiceRegistry newServiceRegistry(Clock clock) {
        return new InMemoryServiceRegistry(clock);
    }

    // -------------------------------------------------------------------------
    // 12. CAS Lease Leader Election Manager (Batch 3)
    // -------------------------------------------------------------------------

    public static LeaderElectionManager newLeaderElectionManager() {
        return new LeaderElectionManager();
    }

    public static LeaderElectionManager newLeaderElectionManager(LeaderElectionManager.LeaseStore store, Clock clock) {
        return new LeaderElectionManager(store, clock);
    }

    // -------------------------------------------------------------------------
    // 13. SWIM Gossip Cluster Membership (Batch 3)
    // -------------------------------------------------------------------------

    public static SwimClusterMembership newSwimMembership(String localNodeId, String localAddress,
                                                          Duration suspicionTimeout, Clock clock) {
        return new SwimClusterMembership(localNodeId, localAddress, suspicionTimeout, clock);
    }

    // -------------------------------------------------------------------------
    // 14. Multi-Tenant Context Resolver (Batch 3)
    // -------------------------------------------------------------------------

    public static TenantContextResolver.Builder tenantResolverBuilder() {
        return TenantContextResolver.builder();
    }

    // -------------------------------------------------------------------------
    // 15. Per-Tenant Quota Enforcer (Batch 3)
    // -------------------------------------------------------------------------

    public static TenantQuotaEnforcer newTenantQuotaEnforcer(TenantQuotaEnforcer.QuotaPolicy defaultPolicy) {
        return new TenantQuotaEnforcer(defaultPolicy);
    }

    public static TenantQuotaEnforcer newTenantQuotaEnforcer(TenantQuotaEnforcer.QuotaPolicy defaultPolicy, Clock clock) {
        return new TenantQuotaEnforcer(defaultPolicy, clock);
    }

    // 16. Blue/Green Traffic Router (Batch 4)
    public static <T> BlueGreenTrafficRouter<T> newBlueGreenRouter(T blue, T green, BlueGreenTrafficRouter.Slot initial) {
        return new BlueGreenTrafficRouter<>(blue, green, initial);
    }

    // 17. Dark Launch Mirror Gate
    public static <Req, Resp> DarkLaunchMirrorGate<Req, Resp> newDarkLaunchGate(
            int mirrorPercent, Function<Req, Resp> primary, Function<Req, Resp> shadow, BiPredicate<Resp, Resp> comparator) {
        return new DarkLaunchMirrorGate<>(mirrorPercent, primary, shadow, comparator);
    }

    // 18. Graceful K8s PreStop Coordinator
    public static GracefulPreStopCoordinator newPreStopCoordinator() {
        return new GracefulPreStopCoordinator();
    }

    // 19. Topology-Aware Zone Router
    public static TopologyZoneRouter newTopologyZoneRouter(List<TopologyZoneRouter.Endpoint> endpoints) {
        return new TopologyZoneRouter(endpoints);
    }

    // 20. S3 Presigned V4 URL Signer
    public static String presignS3V4(S3PresignedV4Signer.PresignRequest request) {
        return S3PresignedV4Signer.presignUrl(request);
    }

    // 21. GCP GCS URI Parser (Batch 5)
    public static com.msp.cloud.gcsuri.GcsUriParser.GcsLocation parseGcsUri(String uri) {
        return com.msp.cloud.gcsuri.GcsUriParser.parse(uri);
    }

    // 22. Docker / OCI Image Ref Parser (Batch 5)
    public static com.msp.cloud.dockerref.DockerImageRefParser.ImageRef parseDockerImageRef(String ref) {
        return com.msp.cloud.dockerref.DockerImageRefParser.parse(ref);
    }

    // 23. Helm Values Deep Merger (Batch 5)
    public static Map<String, Object> mergeHelmValues(Map<String, Object> base, Map<String, Object> override) {
        return com.msp.cloud.helmmerge.HelmValuesDeepMerger.merge(base, override);
    }

    // 24. Terraform HCL .tfvars Reader (Batch 5)
    public static Map<String, Object> parseHclTfvars(String hcl) {
        return com.msp.cloud.hclreader.HclTfvarsReader.parse(hcl);
    }

    // 25. Environment Profile Activator (Batch 5)
    public static boolean matchesEnvProfile(String expression, java.util.Set<String> activeProfiles) {
        return com.msp.cloud.profile.EnvProfileActivator.matches(expression, activeProfiles);
    }

    // 26. Lightweight DI Container (Batch 6)
    public static com.msp.cloud.di.LightweightDiContainer newDiContainer() {
        return new com.msp.cloud.di.LightweightDiContainer();
    }

    // 27. Plugin SPI Loader Guard (Batch 6)
    public static com.msp.cloud.spiguard.PluginSpiLoaderGuard newSpiLoaderGuard(
            java.util.Set<String> allowedPrefixes, int minApi, int maxApi) {
        return new com.msp.cloud.spiguard.PluginSpiLoaderGuard(allowedPrefixes, minApi, maxApi);
    }

    // 28. Module Lifecycle Graph (Batch 6)
    public static com.msp.cloud.lifecycle.ModuleLifecycleGraph newModuleLifecycleGraph() {
        return new com.msp.cloud.lifecycle.ModuleLifecycleGraph();
    }

    // 29. Circuit Config Reloader (Batch 6)
    public static com.msp.cloud.circuitcfg.CircuitConfigReloader newCircuitConfigReloader(
            com.msp.cloud.circuitcfg.CircuitConfigReloader.CircuitConfig initial) {
        return new com.msp.cloud.circuitcfg.CircuitConfigReloader(initial);
    }

    // 30. Rate-Plan Tier Resolver (Batch 6)
    public static com.msp.cloud.rateplan.RatePlanTierResolver newRatePlanTierResolver() {
        return new com.msp.cloud.rateplan.RatePlanTierResolver();
    }

    // 31. Maintenance Mode Gate (Batch 7)
    public static com.msp.cloud.maintgate.MaintenanceModeGate newMaintenanceModeGate() {
        return new com.msp.cloud.maintgate.MaintenanceModeGate();
    }

    // 32. Read-Only Degrade Switch (Batch 7)
    public static com.msp.cloud.readonly.ReadOnlyDegradeSwitch newReadOnlyDegradeSwitch(Clock clock) {
        return new com.msp.cloud.readonly.ReadOnlyDegradeSwitch(clock);
    }

    // 33. Cloud Cost Unit Calculator (Batch 7)
    public static com.msp.cloud.costcalc.CloudCostUnitCalculator.CostBreakdown estimateCloudCost(
            com.msp.cloud.costcalc.CloudCostUnitCalculator.UsageSpec usage,
            com.msp.cloud.costcalc.CloudCostUnitCalculator.RateCard rates) {
        return com.msp.cloud.costcalc.CloudCostUnitCalculator.estimate(usage, rates);
    }

    // 34. Autoscaler HPA Simulator (Batch 7)
    public static com.msp.cloud.hpasim.AutoscalerHpaSimulator newHpaSimulator(
            com.msp.cloud.hpasim.AutoscalerHpaSimulator.HpaPolicy policy, int initialReplicas) {
        return new com.msp.cloud.hpasim.AutoscalerHpaSimulator(policy, initialReplicas);
    }

    // 35. Spot Interruption Handler (Batch 7)
    public static com.msp.cloud.spotint.SpotInterruptionHandler newSpotInterruptionHandler() {
        return new com.msp.cloud.spotint.SpotInterruptionHandler();
    }

    // 36. Backup Manifest Catalog (Batch 8)
    public static com.msp.cloud.backupcat.BackupManifestCatalog newBackupManifestCatalog() {
        return new com.msp.cloud.backupcat.BackupManifestCatalog();
    }

    // 37. Migration Lock Coordinator (Batch 8)
    public static com.msp.cloud.miglock.MigrationLockCoordinator newMigrationLockCoordinator(Clock clock) {
        return new com.msp.cloud.miglock.MigrationLockCoordinator(clock);
    }

    // 38. Version Skew Detector (Batch 8)
    public static com.msp.cloud.versionskew.VersionSkewDetector newVersionSkewDetector(
            String minSupported, String recommended) {
        return new com.msp.cloud.versionskew.VersionSkewDetector(minSupported, recommended);
    }

    // 39. Deprecation & Sunset Tracker (Batch 8)
    public static com.msp.cloud.sunset.DeprecationSunsetTracker newDeprecationSunsetTracker(Clock clock) {
        return new com.msp.cloud.sunset.DeprecationSunsetTracker(clock);
    }

    // 40. Webhook Event Catalog (Batch 8)
    public static com.msp.cloud.webhookcat.WebhookEventCatalog newWebhookEventCatalog() {
        return new com.msp.cloud.webhookcat.WebhookEventCatalog();
    }

    // 41–45. Batch 9 Expansion
    public static com.msp.cloud.compliance.ComplianceAuditSnapshotExporter.ComplianceSnapshot exportComplianceSnapshot(
            String framework, java.time.Instant generatedAt,
            Map<String, String> config, Map<String, java.util.Set<String>> rolePermissions) {
        return com.msp.cloud.compliance.ComplianceAuditSnapshotExporter.export(
                framework, generatedAt, config, rolePermissions);
    }

    public static com.msp.cloud.ipallowlist.IpAllowlistSyncStore newIpAllowlistSyncStore() {
        return new com.msp.cloud.ipallowlist.IpAllowlistSyncStore();
    }

    public static com.msp.cloud.failover.RegionFailoverPlanner.FailoverDecision evaluateRegionFailover(
            com.msp.cloud.failover.RegionFailoverPlanner.RegionHealth primary,
            com.msp.cloud.failover.RegionFailoverPlanner.RegionHealth dr,
            com.msp.cloud.failover.RegionFailoverPlanner.FailoverPolicy policy) {
        return com.msp.cloud.failover.RegionFailoverPlanner.evaluate(primary, dr, policy);
    }

    public static <K, V> com.msp.cloud.warmup.CacheWarmupOrchestrator<K, V> newCacheWarmupOrchestrator(
            double minSuccessRatioForReady) {
        return new com.msp.cloud.warmup.CacheWarmupOrchestrator<>(minSuccessRatioForReady);
    }

    public static com.msp.cloud.checkpoint.BatchJobCheckpointStore newBatchJobCheckpointStore(Clock clock) {
        return new com.msp.cloud.checkpoint.BatchJobCheckpointStore(clock);
    }

    // --- 46–50. Batch 10 Expansion ---
    public static com.msp.cloud.cronelect.DistributedCronSlotElector newDistributedCronSlotElector() {
        return new com.msp.cloud.cronelect.DistributedCronSlotElector();
    }

    public static com.msp.cloud.dualkey.DualKeySecretRotationManager newDualKeySecretRotation(String initialKey) {
        return new com.msp.cloud.dualkey.DualKeySecretRotationManager(initialKey);
    }

    public static com.msp.cloud.buildinfo.BuildInfoGitMetadata buildInfo(
            String appName, String version, String gitCommit, String gitBranch, String buildTimeIso) {
        return new com.msp.cloud.buildinfo.BuildInfoGitMetadata(appName, version, gitCommit, gitBranch, buildTimeIso);
    }

    public static String renderStartupBanner(String appName, String version, String profile, String javaVersion) {
        return com.msp.cloud.banner.StartupBannerRenderer.render(appName, version, profile, javaVersion);
    }

    public static com.msp.cloud.releasegate.ReleaseChecklistAuditor.AuditReport auditReleaseChecklist(
            List<com.msp.cloud.releasegate.ReleaseChecklistAuditor.CheckItem> items) {
        return com.msp.cloud.releasegate.ReleaseChecklistAuditor.evaluate(items);
    }
}
