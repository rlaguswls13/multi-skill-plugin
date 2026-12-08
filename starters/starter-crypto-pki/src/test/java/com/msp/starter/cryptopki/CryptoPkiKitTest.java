package com.msp.starter.cryptopki;

import com.msp.crypto.apikey.ApiKeyValidationResult;
import com.msp.crypto.apikey.ChecksumAlgorithm;
import com.msp.crypto.hotp.HotpAlgorithm;
import com.msp.crypto.hotp.HotpConfig;
import com.msp.crypto.hotp.HotpVerificationResult;
import com.msp.crypto.merkle.MerkleProof;
import com.msp.crypto.merkle.MerkleTree;
import com.msp.crypto.shamir.Share;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.HexFormat;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CryptoPkiKitTest {

    private static final HexFormat HEX = HexFormat.of();

    @Test
    void hkdfSha256MatchesRfc5869TestCase1ThroughFacade() {
        byte[] ikm = HEX.parseHex("0b0b0b0b0b0b0b0b0b0b0b0b0b0b0b0b0b0b0b0b0b0b");
        byte[] salt = HEX.parseHex("000102030405060708090a0b0c");
        byte[] info = HEX.parseHex("f0f1f2f3f4f5f6f7f8f9");

        String okmHex = CryptoPkiKit.hkdfSha256Hex(ikm, salt, info, 42);
        assertEquals(
                "3cb25f25faacd57a90434f64d0362f2a2d2d0a90cf1a5a4c5db02d56ecc4c5bf34007208d5b887185865",
                okmHex);
        assertEquals(64, CryptoPkiKit.hkdfSha512(ikm, salt, info, 64).length);
    }

    @Test
    void shamirSplitEncodeDecodeAndCombineThroughFacade() {
        byte[] masterKey = "production-hsm-unseal-key-2026".getBytes(StandardCharsets.UTF_8);
        List<Share> shares = CryptoPkiKit.splitSecret(masterKey, 3, 5);

        List<Share> quorum = List.of(
                CryptoPkiKit.decodeShare(CryptoPkiKit.encodeShare(shares.get(1))),
                CryptoPkiKit.decodeShare(CryptoPkiKit.encodeShare(shares.get(3))),
                CryptoPkiKit.decodeShare(CryptoPkiKit.encodeShare(shares.get(4)))
        );

        assertArrayEquals(masterKey, CryptoPkiKit.combineShares(quorum));
    }

    @Test
    void hotpGenerateAndLookAheadVerifyThroughFacade() {
        byte[] secret = "12345678901234567890".getBytes(StandardCharsets.US_ASCII);

        assertEquals("755224", CryptoPkiKit.generateHotp(secret, 0));
        assertEquals("287082", CryptoPkiKit.generateHotp(secret, 1));

        HotpVerificationResult res = CryptoPkiKit.verifyHotp(secret, 0, "359152", 5);
        assertTrue(res.valid());
        assertEquals(2L, res.matchedCounter());
        assertEquals(3L, res.nextCounter());

        String sha256Code = CryptoPkiKit.generateHotp(secret, 10, 8, HotpAlgorithm.HMAC_SHA256);
        assertTrue(CryptoPkiKit.verifyHotp(
                secret, 9, sha256Code, 3, new HotpConfig(HotpAlgorithm.HMAC_SHA256, 8)).valid());
    }

    @Test
    void merkleTreeBuildAndVerifyProofThroughFacade() {
        List<String> auditEvents = List.of("audit:1", "audit:2", "audit:3", "audit:4", "audit:5");
        MerkleTree tree = CryptoPkiKit.buildMerkleTree(auditEvents);
        MerkleProof proof = tree.generateProof(3);

        assertTrue(CryptoPkiKit.verifyMerkleProof("audit:4", proof, tree.rootHex()));
        assertFalse(CryptoPkiKit.verifyMerkleProof("audit:tampered", proof, tree.rootHex()));
    }

    @Test
    void prefixedApiKeyGenerateParseAndValidateThroughFacade() {
        String liveKey = CryptoPkiKit.generateApiKey("sk_live");
        assertTrue(CryptoPkiKit.verifyApiKey(liveKey));
        assertEquals("sk_live", CryptoPkiKit.parseApiKey(liveKey).orElseThrow().prefix());

        ApiKeyValidationResult crcCheck = CryptoPkiKit.validateApiKey(
                CryptoPkiKit.generateApiKey("pk_test", 24, ChecksumAlgorithm.CRC32),
                "pk_test",
                ChecksumAlgorithm.CRC32);
        assertTrue(crcCheck.valid());
    }

    @Test
    void endToEndVaultBootstrapWorkflowCombinesAllFiveSkills() {
        // 1. Derive a 32-byte vault root key and a 20-byte HOTP seed from an IKM using HKDF
        byte[] ikm = "hardware-entropy-seed-998877".getBytes(StandardCharsets.UTF_8);
        byte[] salt = "vault-cluster-prod".getBytes(StandardCharsets.UTF_8);
        byte[] rootKey = CryptoPkiKit.hkdfSha256(ikm, salt, "vault-root-key".getBytes(StandardCharsets.UTF_8), 32);
        byte[] hotpSeed = CryptoPkiKit.hkdfSha256(ikm, salt, "admin-hotp-seed".getBytes(StandardCharsets.UTF_8), 20);

        // 2. Split the root key into (2, 3) Shamir shares and recover with 2 custodians
        List<Share> shares = CryptoPkiKit.splitSecret(rootKey, 2, 3);
        byte[] unsealedRootKey = CryptoPkiKit.combineShares(List.of(shares.get(0), shares.get(2)));
        assertArrayEquals(rootKey, unsealedRootKey);

        // 3. Authenticate admin action via HOTP
        String otp = CryptoPkiKit.generateHotp(hotpSeed, 7);
        HotpVerificationResult auth = CryptoPkiKit.verifyHotp(hotpSeed, 5, otp, 5);
        assertTrue(auth.valid());
        assertEquals(8L, auth.nextCounter());

        // 4. Issue prefixed API keys and anchor them into a tamper-evident Merkle audit tree
        String key1 = CryptoPkiKit.generateApiKey("sk_live");
        String key2 = CryptoPkiKit.generateApiKey("sk_live");
        String key3 = CryptoPkiKit.generateApiKey("rk_audit");
        assertTrue(CryptoPkiKit.verifyApiKey(key1));

        MerkleTree auditLog = CryptoPkiKit.buildMerkleTree(List.of(key1, key2, key3));
        MerkleProof proof = auditLog.generateProof(1);
        assertTrue(CryptoPkiKit.verifyMerkleProof(key2, proof, auditLog.rootHex()));
    }
}
