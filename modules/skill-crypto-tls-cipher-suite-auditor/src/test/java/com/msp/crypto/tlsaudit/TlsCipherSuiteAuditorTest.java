package com.msp.crypto.tlsaudit;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TlsCipherSuiteAuditorTest {

    @Test
    void gradesTls13AeadAsA() {
        var r = TlsCipherSuiteAuditor.audit("TLSv1.3", "TLS_AES_256_GCM_SHA384");
        assertEquals(TlsCipherSuiteAuditor.Grade.A, r.grade());
        assertTrue(r.acceptable());
        assertTrue(r.findings().isEmpty());
    }

    @Test
    void failsDeprecatedProtocolOrWeakCipher() {
        var r1 = TlsCipherSuiteAuditor.audit("TLSv1.0", "TLS_ECDHE_RSA_WITH_AES_128_GCM_SHA256");
        assertEquals(TlsCipherSuiteAuditor.Grade.F, r1.grade());
        var r2 = TlsCipherSuiteAuditor.audit("TLSv1.2", "TLS_RSA_WITH_RC4_128_MD5");
        assertEquals(TlsCipherSuiteAuditor.Grade.F, r2.grade());
        assertFalse(r2.acceptable());
    }

    @Test
    void warnsOnLegacyCbcWithoutPfs() {
        var r = TlsCipherSuiteAuditor.audit("TLSv1.2", "TLS_RSA_WITH_AES_256_CBC_SHA256");
        assertEquals(TlsCipherSuiteAuditor.Grade.C, r.grade());
        assertTrue(r.findings().contains("LEGACY_CBC_MODE"));
        assertTrue(r.findings().contains("MISSING_FORWARD_SECRECY"));
    }
}
