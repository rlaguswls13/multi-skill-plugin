package com.msp.val.gdprconsent;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Append-only GDPR/PIPA consent audit ledger recording opt-in grants and revocations per
 * {@code (subjectId, purpose)} and verifying active consent against a minimum required policy version.
 */
public final class GdprConsentAuditLedger {

    public enum Decision { GRANTED, REVOKED }

    public record ConsentRecord(String subjectId, String purpose, int policyVersion, Decision decision, Instant recordedAt) {
        public ConsentRecord {
            Objects.requireNonNull(subjectId, "subjectId cannot be null");
            Objects.requireNonNull(purpose, "purpose cannot be null");
            Objects.requireNonNull(decision, "decision cannot be null");
            Objects.requireNonNull(recordedAt, "recordedAt cannot be null");
            if (policyVersion <= 0) throw new IllegalArgumentException("policyVersion must be positive");
        }
    }

    private final List<ConsentRecord> ledger = new ArrayList<>();

    public synchronized void grant(String subjectId, String purpose, int policyVersion, Instant timestamp) {
        ledger.add(new ConsentRecord(subjectId, purpose, policyVersion, Decision.GRANTED, timestamp));
    }

    public synchronized void revoke(String subjectId, String purpose, int policyVersion, Instant timestamp) {
        ledger.add(new ConsentRecord(subjectId, purpose, policyVersion, Decision.REVOKED, timestamp));
    }

    public synchronized boolean hasValidConsent(String subjectId, String purpose, int minPolicyVersion) {
        ConsentRecord latest = null;
        for (ConsentRecord rec : ledger) {
            if (rec.subjectId().equals(subjectId) && rec.purpose().equals(purpose)) {
                if (latest == null || !rec.recordedAt().isBefore(latest.recordedAt())) {
                    latest = rec;
                }
            }
        }
        return latest != null
                && latest.decision() == Decision.GRANTED
                && latest.policyVersion() >= minPolicyVersion;
    }

    public synchronized List<ConsentRecord> historyFor(String subjectId) {
        return ledger.stream().filter(r -> r.subjectId().equals(subjectId)).toList();
    }
}
