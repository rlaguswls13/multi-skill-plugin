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
import com.msp.obs.prometheus.PrometheusRegistry;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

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
}
