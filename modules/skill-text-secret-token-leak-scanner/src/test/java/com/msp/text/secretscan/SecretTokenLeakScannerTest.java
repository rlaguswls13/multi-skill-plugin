package com.msp.text.secretscan;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SecretTokenLeakScannerTest {

    @Test
    void detectsAwsGithubJwtAndStripeKeys() {
        String log = "aws=AKIAIOSFODNN7EXAMPLE gh=ghp_1234567890abcdefghij123456 "
                + "jwt=eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxMjM0NTY3ODkwIn0.abcdefgh1234 "
                + "stripe=sk_live_1234567890abcdef1234";
        var findings = SecretTokenLeakScanner.scan(log);
        assertEquals(4, findings.size());
        String redacted = SecretTokenLeakScanner.redactAll(log);
        assertTrue(redacted.contains("[REDACTED:AWS_ACCESS_KEY]"));
        assertTrue(redacted.contains("[REDACTED:GITHUB_TOKEN]"));
        assertTrue(redacted.contains("[REDACTED:JWT_TOKEN]"));
        assertTrue(redacted.contains("[REDACTED:GENERIC_API_KEY]"));
    }

    @Test
    void detectsPemPrivateKeyHeader() {
        var findings = SecretTokenLeakScanner.scan("-----BEGIN RSA PRIVATE KEY-----\nMIIE...");
        assertEquals(1, findings.size());
        assertEquals(SecretTokenLeakScanner.SecretType.PEM_PRIVATE_KEY, findings.get(0).type());
    }

    @Test
    void returnsEmptyOnCleanText() {
        assertTrue(SecretTokenLeakScanner.scan("normal log message status=200").isEmpty());
    }
}
