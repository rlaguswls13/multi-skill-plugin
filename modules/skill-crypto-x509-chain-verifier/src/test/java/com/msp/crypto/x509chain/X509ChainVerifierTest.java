package com.msp.crypto.x509chain;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.math.BigInteger;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.cert.X509Certificate;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class X509ChainVerifierTest {

    private static final Instant NOW = Instant.parse("2026-06-15T12:00:00Z");
    private static final Clock FIXED_CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);

    private static KeyPair rootKp;
    private static KeyPair interKp;
    private static KeyPair leafKp;
    private static X509Certificate rootCert;
    private static X509Certificate interCert;
    private static X509Certificate leafCert;

    @BeforeAll
    static void buildValidChain() throws Exception {
        KeyPairGenerator kpg = KeyPairGenerator.getInstance("EC");
        kpg.initialize(256);
        rootKp = kpg.generateKeyPair();
        interKp = kpg.generateKeyPair();
        leafKp = kpg.generateKeyPair();

        rootCert = TestX509CertGenerator.issue(
                "Acme Root CA", rootKp, "Acme Root CA", rootKp.getPrivate(),
                BigInteger.ONE,
                Instant.parse("2025-01-01T00:00:00Z"),
                Instant.parse("2035-01-01T00:00:00Z"),
                true, 2, null, null);

        interCert = TestX509CertGenerator.issue(
                "Acme Intermediate CA", interKp, "Acme Root CA", rootKp.getPrivate(),
                BigInteger.TWO,
                Instant.parse("2025-06-01T00:00:00Z"),
                Instant.parse("2030-06-01T00:00:00Z"),
                true, 0, null, null);

        leafCert = TestX509CertGenerator.issue(
                "api.example.com", leafKp, "Acme Intermediate CA", interKp.getPrivate(),
                BigInteger.TEN,
                Instant.parse("2026-01-01T00:00:00Z"),
                Instant.parse("2027-01-01T00:00:00Z"),
                false, null,
                List.of("api.example.com", "*.svc.example.com"),
                List.of("10.0.0.5"));
    }

    @Test
    void ordersScrambledChainAndVerifiesAgainstTrustAnchorAndHostname() {
        X509ChainVerifier verifier = new X509ChainVerifier(FIXED_CLOCK);

        // Pass scrambled order: intermediate, leaf (trust anchor held separately)
        ChainVerificationResult result = verifier.verify(
                List.of(interCert, leafCert),
                Set.of(rootCert),
                "orders.svc.example.com");

        assertTrue(result.valid(), "Expected valid chain, errors: " + result.errors());
        assertEquals(List.of(leafCert, interCert), result.orderedChain());
        assertTrue(result.errors().isEmpty());
    }

    @Test
    void detectsExpiredCertificateUsingInjectableClock() {
        Clock futureClock = Clock.fixed(Instant.parse("2028-01-01T00:00:00Z"), ZoneOffset.UTC);
        X509ChainVerifier verifier = new X509ChainVerifier(futureClock);

        ChainVerificationResult result = verifier.verify(
                List.of(leafCert, interCert, rootCert), Set.of(rootCert), "api.example.com");

        assertFalse(result.valid());
        assertTrue(result.errors().stream().anyMatch(e -> e.contains("expired")));
    }

    @Test
    void rejectsIntermediateWithoutCaBasicConstraints() throws Exception {
        X509Certificate nonCaInter = TestX509CertGenerator.issue(
                "Fake Non-CA Intermediate", interKp, "Acme Root CA", rootKp.getPrivate(),
                BigInteger.valueOf(20),
                Instant.parse("2025-01-01T00:00:00Z"),
                Instant.parse("2030-01-01T00:00:00Z"),
                false, null, null, null);

        X509Certificate forgedLeaf = TestX509CertGenerator.issue(
                "forged.example.com", leafKp, "Fake Non-CA Intermediate", interKp.getPrivate(),
                BigInteger.valueOf(21),
                Instant.parse("2026-01-01T00:00:00Z"),
                Instant.parse("2027-01-01T00:00:00Z"),
                false, null, List.of("forged.example.com"), null);

        X509ChainVerifier verifier = new X509ChainVerifier(FIXED_CLOCK);
        ChainVerificationResult result = verifier.verify(
                List.of(forgedLeaf, nonCaInter), Set.of(rootCert), "forged.example.com");

        assertFalse(result.valid());
        assertTrue(result.errors().stream().anyMatch(e -> e.contains("not a CA")));
    }

    @Test
    void rejectsWrongCryptographicSignature() throws Exception {
        KeyPairGenerator kpg = KeyPairGenerator.getInstance("EC");
        kpg.initialize(256);
        KeyPair attackerKp = kpg.generateKeyPair();

        // Claims issuer is "Acme Intermediate CA" but signed by attacker's private key
        X509Certificate spoofedLeaf = TestX509CertGenerator.issue(
                "api.example.com", leafKp, "Acme Intermediate CA", attackerKp.getPrivate(),
                BigInteger.valueOf(30),
                Instant.parse("2026-01-01T00:00:00Z"),
                Instant.parse("2027-01-01T00:00:00Z"),
                false, null, List.of("api.example.com"), null);

        X509ChainVerifier verifier = new X509ChainVerifier(FIXED_CLOCK);
        ChainVerificationResult result = verifier.verify(
                List.of(spoofedLeaf, interCert), Set.of(rootCert), "api.example.com");

        assertFalse(result.valid());
        assertTrue(result.errors().stream().anyMatch(e -> e.contains("Signature verification failed")));
    }

    @Test
    void rejectsHostnameMismatchAndEmptyChain() {
        X509ChainVerifier verifier = new X509ChainVerifier(FIXED_CLOCK);

        ChainVerificationResult hostMismatch = verifier.verify(
                List.of(leafCert, interCert, rootCert), Set.of(rootCert), "evil.example.com");
        assertFalse(hostMismatch.valid());
        assertTrue(hostMismatch.errors().stream().anyMatch(e -> e.contains("does not match expected hostname")));

        ChainVerificationResult emptyResult = verifier.verify(List.of());
        assertFalse(emptyResult.valid());
    }
}
