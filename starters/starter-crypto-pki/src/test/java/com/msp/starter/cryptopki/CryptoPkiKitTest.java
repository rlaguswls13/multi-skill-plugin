package com.msp.starter.cryptopki;

import com.msp.crypto.aesgcmsiv.AesGcmSivCiphertext;
import com.msp.crypto.apikey.ApiKeyValidationResult;
import com.msp.crypto.apikey.ChecksumAlgorithm;
import com.msp.crypto.envelope.EncryptedEnvelope;
import com.msp.crypto.envelope.InMemoryAesGcmKeyWrappingProvider;
import com.msp.crypto.hotp.HotpAlgorithm;
import com.msp.crypto.hotp.HotpConfig;
import com.msp.crypto.hotp.HotpVerificationResult;
import com.msp.crypto.merkle.MerkleProof;
import com.msp.crypto.merkle.MerkleTree;
import com.msp.crypto.pbkdf2.Pbkdf2Config;
import com.msp.crypto.shamir.Share;
import com.msp.crypto.webauthn.AuthenticatorData;
import com.msp.crypto.webauthn.AuthenticatorFlags;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;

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

    @Test
    void pbkdf2HashVerifyAndRehashCheckThroughFacade() {
        String phc = CryptoPkiKit.hashPassword("EnterpriseP@ss2026", Pbkdf2Config.withIterations(15_000));
        assertTrue(phc.startsWith("$pbkdf2-sha512$i=15000$"));
        assertTrue(CryptoPkiKit.verifyPassword("EnterpriseP@ss2026", phc));
        assertFalse(CryptoPkiKit.verifyPassword("WrongP@ss", phc));
        assertTrue(CryptoPkiKit.passwordNeedsRehash(phc, 210_000));
    }

    @Test
    void aesGcmSivDeterministicEncryptionThroughFacade() throws Exception {
        byte[] key = CryptoPkiKit.hkdfSha256(
                "master-ikm".getBytes(StandardCharsets.UTF_8),
                "siv-salt".getBytes(StandardCharsets.UTF_8),
                "aes-gcm-siv".getBytes(StandardCharsets.UTF_8),
                32);
        byte[] nonce = "fixed-nonce!".getBytes(StandardCharsets.US_ASCII);
        byte[] aad = "users.email".getBytes(StandardCharsets.UTF_8);
        byte[] plaintext = "bob@example.com".getBytes(StandardCharsets.UTF_8);

        String sealed1 = CryptoPkiKit.encryptAesGcmSivBase64(key, nonce, plaintext, aad);
        String sealed2 = CryptoPkiKit.encryptAesGcmSivBase64(key, nonce, plaintext, aad);
        assertEquals(sealed1, sealed2);
        assertArrayEquals(plaintext, CryptoPkiKit.decryptAesGcmSivBase64(key, nonce, sealed1, aad));

        AesGcmSivCiphertext ct = CryptoPkiKit.encryptAesGcmSiv(key, nonce, plaintext, aad);
        assertArrayEquals(plaintext, CryptoPkiKit.decryptAesGcmSiv(key, nonce, ct, aad));
    }

    @Test
    void chacha20Poly1305CodecThroughFacade() throws Exception {
        byte[] key = CryptoPkiKit.generateChaCha20Key();
        byte[] payload = "realtime-telemetry-packet".getBytes(StandardCharsets.UTF_8);
        byte[] aad = "channel:7".getBytes(StandardCharsets.UTF_8);

        String b64 = CryptoPkiKit.encryptChaCha20Base64(key, payload, aad);
        assertArrayEquals(payload, CryptoPkiKit.decryptChaCha20Base64(key, b64, aad));
    }

    @Test
    void envelopeEncryptionAndKekRotationThroughFacade() throws Exception {
        InMemoryAesGcmKeyWrappingProvider kms = CryptoPkiKit.createInMemoryKekProvider(
                "kek-v1", InMemoryAesGcmKeyWrappingProvider.generateKek());
        byte[] secretDoc = "financial-ledger-entry".getBytes(StandardCharsets.UTF_8);
        byte[] aad = "tenant:fin-01".getBytes(StandardCharsets.UTF_8);

        EncryptedEnvelope v1 = CryptoPkiKit.envelopeEncrypt(kms, secretDoc, aad);
        assertEquals("kek-v1", v1.keyId());
        assertArrayEquals(secretDoc, CryptoPkiKit.envelopeDecrypt(kms, v1, aad));

        kms.rotateActiveKey("kek-v2", InMemoryAesGcmKeyWrappingProvider.generateKek());
        EncryptedEnvelope v2 = CryptoPkiKit.envelopeRewrap(kms, v1);
        assertEquals("kek-v2", v2.keyId());
        assertArrayEquals(v1.ciphertextWithTag(), v2.ciphertextWithTag());
        assertArrayEquals(secretDoc, CryptoPkiKit.envelopeDecrypt(kms, v2, aad));
    }

    @Test
    void webAuthnAuthenticatorDataParsingThroughFacade() throws Exception {
        byte[] rpIdHash = MessageDigest.getInstance("SHA-256")
                .digest("auth.example.com".getBytes(StandardCharsets.UTF_8));
        byte[] aaguid = HEX.parseHex("f8a011f38c0a4d15800617111f9edc7d");
        byte[] credId = HEX.parseHex("aabbccddeeff00112233445566778899");
        byte[] coseKey = HEX.parseHex("a201020326");

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.write(rpIdHash);
        out.write((byte) (AuthenticatorFlags.FLAG_UP | AuthenticatorFlags.FLAG_UV | AuthenticatorFlags.FLAG_AT));
        out.write(ByteBuffer.allocate(4).putInt(12).array());
        out.write(aaguid);
        out.write(ByteBuffer.allocate(2).putShort((short) credId.length).array());
        out.write(credId);
        out.write(coseKey);

        AuthenticatorData parsed = CryptoPkiKit.parseWebAuthnAuthenticatorData(out.toByteArray());
        assertTrue(parsed.matchesRpId("auth.example.com"));
        assertTrue(parsed.flags().userPresent());
        assertTrue(parsed.flags().userVerified());
        assertEquals(12L, parsed.signCount());
        assertEquals(
                UUID.fromString("f8a011f3-8c0a-4d15-8006-17111f9edc7d"),
                parsed.attestedCredentialData().orElseThrow().aaguidUuid());
    }
}
