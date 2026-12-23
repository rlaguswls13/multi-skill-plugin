package com.msp.crypto.tlsaudit;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Pure Java 21 TLS protocol version and cipher suite security grade auditor.
 */
public final class TlsCipherSuiteAuditor {

    public enum Grade { A, B, C, F }

    public record AuditReport(String protocol, String cipherSuite, Grade grade, List<String> findings) {
        public boolean acceptable() {
            return grade == Grade.A || grade == Grade.B;
        }
    }

    private TlsCipherSuiteAuditor() {
    }

    public static AuditReport audit(String protocol, String cipherSuite) {
        Objects.requireNonNull(protocol, "protocol must not be null");
        Objects.requireNonNull(cipherSuite, "cipherSuite must not be null");
        String proto = protocol.trim().toUpperCase(Locale.ROOT);
        String suite = cipherSuite.trim().toUpperCase(Locale.ROOT);
        List<String> findings = new ArrayList<>();
        boolean critical = false;
        boolean warning = false;

        if (proto.equals("SSLV3") || proto.equals("TLSV1") || proto.equals("TLSV1.0") || proto.equals("TLSV1.1")) {
            findings.add("DEPRECATED_PROTOCOL:" + proto);
            critical = true;
        }
        if (suite.contains("NULL") || suite.contains("EXPORT") || suite.contains("ANON") || suite.contains("RC4") || suite.contains("3DES") || suite.contains("_DES_")) {
            findings.add("WEAK_OR_BROKEN_CIPHER");
            critical = true;
        }
        if (suite.endsWith("_MD5") || suite.endsWith("_SHA")) {
            findings.add("WEAK_MAC_HASH");
            critical = true;
        }
        boolean aead = suite.contains("GCM") || suite.contains("CHACHA20");
        if (!aead && suite.contains("CBC")) {
            findings.add("LEGACY_CBC_MODE");
            warning = true;
        }
        boolean pfs = suite.startsWith("TLS_AES_") || suite.startsWith("TLS_CHACHA20_")
                || suite.contains("ECDHE") || suite.contains("DHE");
        if (!pfs) {
            findings.add("MISSING_FORWARD_SECRECY");
            warning = true;
        }

        Grade grade;
        if (critical) {
            grade = Grade.F;
        } else if (proto.equals("TLSV1.3") && aead) {
            grade = Grade.A;
        } else if (proto.equals("TLSV1.2") && aead && pfs) {
            grade = Grade.A;
        } else if (warning) {
            grade = Grade.C;
        } else {
            grade = Grade.B;
        }
        return new AuditReport(protocol, cipherSuite, grade, List.copyOf(findings));
    }
}
