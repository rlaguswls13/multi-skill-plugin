package com.msp.starter.obsdiag;

import com.msp.obs.apdex.ApdexCalculator;
import com.msp.obs.apdex.ApdexReport;
import com.msp.obs.auditchain.AuditEntry;
import com.msp.obs.auditchain.AuditTrailHashChain;
import com.msp.obs.auditchain.ChainVerificationResult;
import com.msp.obs.clfparser.AccessLogEntry;
import com.msp.obs.clfparser.ClfLogParser;
import com.msp.obs.excfingerprint.ExceptionFingerprint;
import com.msp.obs.excfingerprint.ExceptionFingerprinter;
import com.msp.obs.excfingerprint.FingerprintConfig;
import com.msp.obs.headsampler.HeadBasedTraceSampler;
import com.msp.obs.otlp.OtlpResource;
import com.msp.obs.otlp.OtlpSpan;
import com.msp.obs.otlp.OtlpSpanJsonSerializer;
import com.msp.obs.prometheus.PrometheusRegistry;
import com.msp.obs.ringtracer.RingSpanTracer;
import com.msp.obs.statsd.StatsdCodec;
import com.msp.obs.statsd.StatsdMetric;
import com.msp.obs.tailsampler.TailBasedTraceSampler;
import com.msp.obs.tailsampler.TailSamplingConfig;

import java.time.Clock;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.function.DoubleSupplier;

/**
 * Unified Facade Kit for Group G12: Observability, Logging, Tracing, Metrics &amp; Diagnostics.
 */
public final class ObservabilityDiagKit {

    private ObservabilityDiagKit() {
    }

    // 1. Prometheus Text Exposition Format (0.0.4)
    public static PrometheusRegistry newPrometheusRegistry() {
        return new PrometheusRegistry();
    }

    // 2. Apdex Satisfaction Score Calculator
    public static ApdexCalculator newApdexCalculator(double thresholdMs) {
        return new ApdexCalculator(thresholdMs);
    }

    public static ApdexReport calculateApdex(double thresholdMs, double... latenciesMs) {
        return ApdexCalculator.calculate(thresholdMs, latenciesMs);
    }

    public static ApdexReport calculateApdex(double thresholdMs, Collection<Double> latenciesMs) {
        return ApdexCalculator.calculate(thresholdMs, latenciesMs);
    }

    // 3. Tamper-Evident SHA-256 Audit Trail Hash Chain
    public static AuditTrailHashChain newAuditChain() {
        return new AuditTrailHashChain();
    }

    public static ChainVerificationResult verifyAuditChain(List<AuditEntry> entries) {
        return AuditTrailHashChain.verify(entries);
    }

    // 4. Sentry-Style Exception Fingerprint Hasher
    public static ExceptionFingerprint fingerprintException(Throwable throwable) {
        return ExceptionFingerprinter.fingerprint(throwable);
    }

    public static ExceptionFingerprint fingerprintException(Throwable throwable, FingerprintConfig config) {
        return ExceptionFingerprinter.fingerprint(throwable, config);
    }

    public static String normalizeExceptionMessage(String message) {
        return ExceptionFingerprinter.normalizeMessage(message);
    }

    // 5. Apache/Nginx CLF & Combined Access Log Parser
    public static AccessLogEntry parseAccessLog(String line) {
        return ClfLogParser.parse(line);
    }

    public static Optional<AccessLogEntry> tryParseAccessLog(String line) {
        return ClfLogParser.tryParse(line);
    }

    public static List<AccessLogEntry> parseAccessLogs(List<String> lines) {
        return ClfLogParser.parseAll(lines);
    }

    // 6. StatsD & DogStatsD Packet Formatter / Parser
    public static String formatStatsd(StatsdMetric metric) {
        return StatsdCodec.format(metric);
    }

    public static String formatStatsdBatch(List<StatsdMetric> metrics) {
        return StatsdCodec.formatBatch(metrics);
    }

    public static StatsdMetric parseStatsd(String packet) {
        return StatsdCodec.parse(packet);
    }

    public static Optional<StatsdMetric> tryParseStatsd(String packet) {
        return StatsdCodec.tryParse(packet);
    }

    public static List<StatsdMetric> parseStatsdBatch(String payload) {
        return StatsdCodec.parseBatch(payload);
    }

    // 7. OpenTelemetry OTLP/JSON Span Serializer
    public static String serializeOtlpSpans(String serviceName, List<OtlpSpan> spans) {
        return OtlpSpanJsonSerializer.serialize(serviceName, spans);
    }

    public static String serializeOtlpSpans(OtlpResource resource, List<OtlpSpan> spans) {
        return OtlpSpanJsonSerializer.serialize(resource, spans);
    }

    // 8. In-Memory Ring-Buffer Span Tracer
    public static RingSpanTracer newRingSpanTracer(int capacity) {
        return new RingSpanTracer(capacity);
    }

    public static RingSpanTracer newRingSpanTracer(int capacity, Clock clock) {
        return new RingSpanTracer(capacity, clock);
    }

    // 9. Tail-Based Trace Sampler
    public static TailBasedTraceSampler newTailBasedTraceSampler(long maxDurationMs, double fallbackSampleRate) {
        return new TailBasedTraceSampler(TailSamplingConfig.of(maxDurationMs, fallbackSampleRate));
    }

    public static TailBasedTraceSampler newTailBasedTraceSampler(TailSamplingConfig config) {
        return new TailBasedTraceSampler(config);
    }

    public static TailBasedTraceSampler newTailBasedTraceSampler(
            TailSamplingConfig config, DoubleSupplier randomSupplier) {
        return new TailBasedTraceSampler(config, randomSupplier);
    }

    // 10. Head-Based Trace Sampler
    public static HeadBasedTraceSampler newHeadBasedTraceSampler(double sampleRatio, int maxSamplesPerSecond) {
        return new HeadBasedTraceSampler(sampleRatio, maxSamplesPerSecond);
    }

    public static HeadBasedTraceSampler newHeadBasedTraceSampler(
            double sampleRatio, int maxSamplesPerSecond, Clock clock) {
        return new HeadBasedTraceSampler(sampleRatio, maxSamplesPerSecond, clock);
    }
}
