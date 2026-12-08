package com.msp.obs.auditchain;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class AuditTrailHashChainTest {

    @Test
    void shouldAppendEntriesAndVerifyValidChain() {
        AuditTrailHashChain chain = new AuditTrailHashChain();
        AuditEntry e0 = chain.append(Instant.parse("2026-01-01T00:00:00Z"), "alice", "LOGIN", "{\"ip\":\"10.0.0.1\"}");
        AuditEntry e1 = chain.append(Instant.parse("2026-01-01T00:01:00Z"), "alice", "ROLE_GRANT", "{\"role\":\"ADMIN\"}");
        AuditEntry e2 = chain.append(Instant.parse("2026-01-01T00:02:00Z"), "bob", "DELETE_KEY", "{\"keyId\":\"k-9\"}");

        assertEquals(AuditTrailHashChain.GENESIS_HASH, e0.previousHash());
        assertEquals(e0.hash(), e1.previousHash());
        assertEquals(e1.hash(), e2.previousHash());
        assertEquals(e2.hash(), chain.headHash());
        assertEquals(3, chain.size());

        ChainVerificationResult result = chain.verifyChain();
        assertTrue(result.valid());
        assertEquals(3, result.verifiedCount());
        assertEquals(-1, result.tamperedIndex());
        assertEquals("OK", result.reason());
    }

    @Test
    void shouldVerifyEmptyChainSuccessfully() {
        AuditTrailHashChain chain = new AuditTrailHashChain();
        assertEquals(AuditTrailHashChain.GENESIS_HASH, chain.headHash());
        ChainVerificationResult result = chain.verifyChain();
        assertTrue(result.valid());
        assertEquals(0, result.verifiedCount());
        assertEquals(-1, result.tamperedIndex());
    }

    @Test
    void shouldDetectPayloadTamperingAtExactIndex() {
        AuditTrailHashChain chain = new AuditTrailHashChain();
        chain.append(Instant.parse("2026-01-01T00:00:00Z"), "alice", "LOGIN", "ok");
        chain.append(Instant.parse("2026-01-01T00:01:00Z"), "alice", "TRANSFER", "amount=100");
        chain.append(Instant.parse("2026-01-01T00:02:00Z"), "alice", "LOGOUT", "ok");

        List<AuditEntry> tampered = new ArrayList<>(chain.entries());
        AuditEntry orig = tampered.get(1);
        tampered.set(1, new AuditEntry(
                orig.index(), orig.timestamp(), orig.actor(), orig.action(),
                "amount=999999", orig.previousHash(), orig.hash()));

        ChainVerificationResult result = AuditTrailHashChain.verify(tampered);
        assertFalse(result.valid());
        assertEquals(1, result.tamperedIndex());
        assertEquals("HASH_MISMATCH", result.reason());
    }

    @Test
    void shouldDetectBrokenPreviousHashLinkWhenEntryRehashed() {
        AuditTrailHashChain chain = new AuditTrailHashChain();
        chain.append(Instant.parse("2026-01-01T00:00:00Z"), "alice", "A", "p0");
        chain.append(Instant.parse("2026-01-01T00:01:00Z"), "alice", "B", "p1");
        chain.append(Instant.parse("2026-01-01T00:02:00Z"), "alice", "C", "p2");

        // Attacker modifies entry 1 AND recomputes entry 1's own hash, but entry 2 still points to original hash
        List<AuditEntry> tampered = new ArrayList<>(chain.entries());
        AuditEntry orig1 = tampered.get(1);
        String forgedHash = AuditTrailHashChain.computeHash(
                orig1.index(), orig1.timestamp(), orig1.actor(), orig1.action(), "p1-forged", orig1.previousHash());
        tampered.set(1, new AuditEntry(
                orig1.index(), orig1.timestamp(), orig1.actor(), orig1.action(),
                "p1-forged", orig1.previousHash(), forgedHash));

        ChainVerificationResult result = AuditTrailHashChain.verify(tampered);
        assertFalse(result.valid());
        assertEquals(2, result.tamperedIndex());
        assertEquals("PREVIOUS_HASH_MISMATCH", result.reason());
    }

    @Test
    void shouldDetectIndexMismatchAndGenesisTampering() {
        AuditTrailHashChain chain = new AuditTrailHashChain();
        chain.append(Instant.parse("2026-01-01T00:00:00Z"), "sys", "BOOT", "ok");
        chain.append(Instant.parse("2026-01-01T00:01:00Z"), "sys", "READY", "ok");

        // Deleting entry 0 causes index mismatch at position 0
        List<AuditEntry> truncated = List.of(chain.entries().get(1));
        ChainVerificationResult result = AuditTrailHashChain.verify(truncated);
        assertFalse(result.valid());
        assertEquals(0, result.tamperedIndex());
        assertEquals("INDEX_MISMATCH", result.reason());
    }

    @Test
    void shouldProduceDeterministicHashesAndRejectInvalidInputs() {
        Instant fixed = Instant.parse("2026-06-15T12:00:00Z");
        AuditTrailHashChain c1 = new AuditTrailHashChain();
        AuditTrailHashChain c2 = new AuditTrailHashChain();

        assertEquals(
                c1.append(fixed, "svc", "DEPLOY", "v1.2").hash(),
                c2.append(fixed, "svc", "DEPLOY", "v1.2").hash()
        );
        assertEquals(64, c1.headHash().length());

        assertThrows(IllegalArgumentException.class, () -> c1.append("", "DEPLOY", "v1"));
        assertThrows(IllegalArgumentException.class, () -> c1.append("svc", "   ", "v1"));
        assertThrows(NullPointerException.class, () -> c1.append("svc", "DEPLOY", null));
    }
}
