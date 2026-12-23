package com.msp.starter.cryptopki;

import com.msp.crypto.aesgcmsiv.AesGcmSivCiphertext;
import com.msp.crypto.apikey.ApiKeyValidationResult;
import com.msp.crypto.apikey.ChecksumAlgorithm;
import com.msp.crypto.csr.Pkcs10Csr;
import com.msp.crypto.envelope.EncryptedEnvelope;
import com.msp.crypto.envelope.InMemoryAesGcmKeyWrappingProvider;
import com.msp.crypto.hotp.HotpAlgorithm;
import com.msp.crypto.hotp.HotpConfig;
import com.msp.crypto.hotp.HotpVerificationResult;
import com.msp.crypto.merkle.MerkleProof;
import com.msp.crypto.merkle.MerkleTree;
import com.msp.crypto.pbkdf2.Pbkdf2Config;
import com.msp.crypto.shamir.Share;
import com.msp.crypto.sshkey.SshAuthorizedKey;
import com.msp.crypto.sshkey.SshKeyType;
import com.msp.crypto.webauthn.AuthenticatorData;
import com.msp.crypto.webauthn.AuthenticatorFlags;
import com.msp.crypto.x509chain.ChainVerificationResult;
import com.msp.crypto.x509san.ExtractedSans;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.math.BigInteger;
import java.net.InetAddress;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.Signature;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HexFormat;
import java.util.List;
import java.util.Set;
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

    @Test
    void pemPkcs1AndPkcs8ConversionThroughFacade() throws Exception {
        KeyPairGenerator kpg = KeyPairGenerator.getInstance("RSA");
        kpg.initialize(2048);
        KeyPair kp = kpg.generateKeyPair();

        String pkcs1Priv = CryptoPkiKit.toPkcs1Pem((RSAPrivateKey) kp.getPrivate());
        assertTrue(pkcs1Priv.startsWith("-----BEGIN RSA PRIVATE KEY-----\n"));
        String pkcs8Priv = CryptoPkiKit.pkcs1PrivatePemToPkcs8Pem(pkcs1Priv);
        assertTrue(pkcs8Priv.startsWith("-----BEGIN PRIVATE KEY-----\n"));
        assertEquals(pkcs1Priv, CryptoPkiKit.pkcs8PrivatePemToPkcs1Pem(pkcs8Priv));

        PrivateKey restoredPriv = CryptoPkiKit.parsePemPrivateKey(pkcs1Priv);
        assertArrayEquals(kp.getPrivate().getEncoded(), restoredPriv.getEncoded());

        String pkcs1Pub = CryptoPkiKit.toPkcs1Pem((RSAPublicKey) kp.getPublic());
        String spkiPub = CryptoPkiKit.pkcs1PublicPemToPkcs8Pem(pkcs1Pub);
        PublicKey restoredPub = CryptoPkiKit.parsePemPublicKey(spkiPub);
        assertArrayEquals(kp.getPublic().getEncoded(), restoredPub.getEncoded());
    }

    @Test
    void pkcs10CsrBuildAndVerifyThroughFacade() throws Exception {
        KeyPairGenerator kpg = KeyPairGenerator.getInstance("EC");
        kpg.initialize(256);
        KeyPair kp = kpg.generateKeyPair();

        Pkcs10Csr csr = CryptoPkiKit.csrBuilder()
                .commonName("mtls.example.com")
                .organization("MSP Security")
                .country("KR")
                .addSanDns("mtls.example.com")
                .addSanDns("*.mtls.example.com")
                .addSanIp("10.10.0.1")
                .build(kp);

        assertTrue(CryptoPkiKit.verifyCsrDer(csr.der()));
        assertTrue(CryptoPkiKit.verifyCsrPem(csr.pem()));
        assertEquals("SHA256withECDSA", csr.signatureAlgorithm());
    }

    @Test
    void x509ChainVerifyThroughFacade() throws Exception {
        KeyPairGenerator kpg = KeyPairGenerator.getInstance("EC");
        kpg.initialize(256);
        KeyPair rootKp = kpg.generateKeyPair();
        KeyPair leafKp = kpg.generateKeyPair();

        X509Certificate root = issueTestCert("MSP Root CA", rootKp, "MSP Root CA", rootKp.getPrivate(),
                BigInteger.ONE, true, List.of(), List.of());
        X509Certificate leaf = issueTestCert("svc.example.com", leafKp, "MSP Root CA", rootKp.getPrivate(),
                BigInteger.TWO, false, List.of("*.svc.example.com", "svc.example.com"), List.of("10.0.1.5"));

        Clock fixedClock = Clock.fixed(Instant.parse("2026-06-15T00:00:00Z"), ZoneOffset.UTC);
        ChainVerificationResult res = CryptoPkiKit.verifyX509Chain(
                List.of(root, leaf), Set.of(root), "api.svc.example.com", fixedClock);

        assertTrue(res.valid(), "Unexpected errors: " + res.errors());
        assertEquals(List.of(leaf, root), res.orderedChain());
    }

    @Test
    void x509SanExtractorAndRfc6125MatcherThroughFacade() throws Exception {
        KeyPairGenerator kpg = KeyPairGenerator.getInstance("EC");
        kpg.initialize(256);
        KeyPair kp = kpg.generateKeyPair();

        X509Certificate cert = issueTestCert("edge.example.com", kp, "edge.example.com", kp.getPrivate(),
                BigInteger.TEN, false, List.of("*.edge.example.com"), List.of("192.168.50.1"));

        ExtractedSans sans = CryptoPkiKit.extractX509Sans(cert);
        assertEquals(List.of("*.edge.example.com"), sans.dnsNames());
        assertEquals(List.of("192.168.50.1"), sans.ipAddresses());
        assertTrue(CryptoPkiKit.matchesX509Hostname(cert, "node1.edge.example.com"));
        assertFalse(CryptoPkiKit.matchesX509Hostname(cert, "a.b.edge.example.com"));
        assertTrue(CryptoPkiKit.matchesRfc6125Pattern("*.example.com", "api.example.com"));
    }

    @Test
    void sshAuthorizedKeysParseAndConvertThroughFacade() throws Exception {
        KeyPairGenerator edGen = KeyPairGenerator.getInstance("Ed25519");
        KeyPair edKp = edGen.generateKeyPair();

        String line = "from=\"10.0.0.0/8\",no-pty " + CryptoPkiKit.formatSshPublicKey(edKp.getPublic(), "ops@bastion");
        SshAuthorizedKey parsed = CryptoPkiKit.parseSshAuthorizedKey(line).orElseThrow();

        assertEquals(SshKeyType.SSH_ED25519, parsed.keyType());
        assertEquals("10.0.0.0/8", parsed.options().get("from"));
        assertEquals("ops@bastion", parsed.comment());
        assertTrue(parsed.sha256Fingerprint().startsWith("SHA256:"));

        PublicKey restored = CryptoPkiKit.sshKeyToPublicKey(parsed);
        assertArrayEquals(edKp.getPublic().getEncoded(), restored.getEncoded());
    }

    // --- Minimal pure-Java DER X.509 v3 helper for starter integration tests ---

    private static X509Certificate issueTestCert(
            String subjectCn, KeyPair subjectKp, String issuerCn, PrivateKey issuerKey,
            BigInteger serial, boolean isCa, List<String> dns, List<String> ips) throws Exception {
        byte[] sigAlg = seq(tlv(0x06, new byte[]{0x2a, (byte) 0x86, 0x48, (byte) 0xce, 0x3d, 0x04, 0x03, 0x02}));
        byte[] validity = seq(
                tlv(0x18, "20250101000000Z".getBytes(StandardCharsets.US_ASCII)),
                tlv(0x18, "20350101000000Z".getBytes(StandardCharsets.US_ASCII)));

        ByteArrayOutputStream tbs = new ByteArrayOutputStream();
        tbs.writeBytes(tlv(0xA0, tlv(0x02, BigInteger.TWO.toByteArray())));
        tbs.writeBytes(tlv(0x02, serial.toByteArray()));
        tbs.writeBytes(sigAlg);
        tbs.writeBytes(cnName(issuerCn));
        tbs.writeBytes(validity);
        tbs.writeBytes(cnName(subjectCn));
        tbs.writeBytes(subjectKp.getPublic().getEncoded());

        ByteArrayOutputStream exts = new ByteArrayOutputStream();
        if (isCa) {
            exts.writeBytes(seq(
                    tlv(0x06, new byte[]{0x55, 0x1d, 0x13}),
                    new byte[]{0x01, 0x01, (byte) 0xFF},
                    tlv(0x04, seq(new byte[]{0x01, 0x01, (byte) 0xFF}))));
        }
        if (!dns.isEmpty() || !ips.isEmpty()) {
            ByteArrayOutputStream gn = new ByteArrayOutputStream();
            for (String d : dns) gn.writeBytes(tlv(0x82, d.getBytes(StandardCharsets.US_ASCII)));
            for (String ip : ips) gn.writeBytes(tlv(0x87, InetAddress.getByName(ip).getAddress()));
            exts.writeBytes(seq(
                    tlv(0x06, new byte[]{0x55, 0x1d, 0x11}),
                    tlv(0x04, tlv(0x30, gn.toByteArray()))));
        }
        if (exts.size() > 0) {
            tbs.writeBytes(tlv(0xA3, tlv(0x30, exts.toByteArray())));
        }

        byte[] tbsDer = tlv(0x30, tbs.toByteArray());
        Signature sig = Signature.getInstance("SHA256withECDSA");
        sig.initSign(issuerKey);
        sig.update(tbsDer);
        byte[] sigBytes = sig.sign();
        byte[] bitString = new byte[sigBytes.length + 1];
        System.arraycopy(sigBytes, 0, bitString, 1, sigBytes.length);

        byte[] certDer = seq(tbsDer, sigAlg, tlv(0x03, bitString));
        return (X509Certificate) CertificateFactory.getInstance("X.509")
                .generateCertificate(new ByteArrayInputStream(certDer));
    }

    private static byte[] cnName(String cn) {
        return seq(tlv(0x31, seq(
                tlv(0x06, new byte[]{0x55, 0x04, 0x03}),
                tlv(0x0C, cn.getBytes(StandardCharsets.UTF_8)))));
    }

    private static byte[] seq(byte[]... parts) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (byte[] p : parts) out.writeBytes(p);
        return tlv(0x30, out.toByteArray());
    }

    private static byte[] tlv(int tag, byte[] content) {
        ByteArrayOutputStream out = new ByteArrayOutputStream(content.length + 5);
        out.write(tag);
        int len = content.length;
        if (len < 128) {
            out.write(len);
        } else if (len <= 0xFF) {
            out.write(0x81);
            out.write(len);
        } else {
            out.write(0x82);
            out.write((len >> 8) & 0xFF);
            out.write(len & 0xFF);
        }
        out.writeBytes(content);
        return out.toByteArray();
    }

    @Test
    void batch4CryptoSkillsThroughFacade() {
        var kp = CryptoPkiKit.generateEd25519KeyPair();
        String sig = CryptoPkiKit.signEd25519Base64Url("hello-b4", kp.getPrivate());
        assertTrue(CryptoPkiKit.verifyEd25519Base64Url("hello-b4", sig, kp.getPublic()));

        byte[] p1363 = new byte[64];
        p1363[0] = 0x7F;
        p1363[63] = 0x05;
        byte[] der = CryptoPkiKit.ecdsaP1363ToDer(p1363);
        assertArrayEquals(p1363, CryptoPkiKit.ecdsaDerToP1363(der, com.msp.crypto.ecdsaconv.EcdsaSignatureConverter.Curve.P256));

        var signer = CryptoPkiKit.newHmacRequestSigner("secret");
        Instant ts = Instant.parse("2026-12-15T00:00:00Z");
        var req = new com.msp.crypto.hmacreq.HmacRequestSigner.RequestSpec("GET", "/v4", java.util.Map.of(), null, ts);
        String hmac = signer.sign(req);
        assertTrue(signer.verify(req, hmac, ts, java.time.Duration.ofMinutes(1)));

        assertTrue(CryptoPkiKit.timingSafeEqualsUtf8(hmac, hmac));
        assertTrue(CryptoPkiKit.blake2b512Hex("abc").startsWith("ba80a53f981c4d0d"));
    }

    @Test
    void batch5CryptoSkillsThroughFacade() {
        byte[] sipKey = new byte[16];
        for (int i = 0; i < 16; i++) sipKey[i] = (byte) i;
        assertEquals(0x726fdb47dd0e0e31L, CryptoPkiKit.sipHash24(sipKey, new byte[0]));

        var ecKp = com.msp.crypto.jwtecdsa.JwtEcdsaSigner.generateKeyPair(
                com.msp.crypto.jwtecdsa.JwtEcdsaSigner.Algorithm.ES256);
        String ecJwt = CryptoPkiKit.signJwtEcdsa("{\"sub\":\"u1\"}", ecKp.getPrivate(),
                com.msp.crypto.jwtecdsa.JwtEcdsaSigner.Algorithm.ES256);
        assertEquals("{\"sub\":\"u1\"}", CryptoPkiKit.verifyJwtEcdsa(ecJwt, ecKp.getPublic(),
                com.msp.crypto.jwtecdsa.JwtEcdsaSigner.Algorithm.ES256).payloadJson());

        var edKp = CryptoPkiKit.generateEd25519KeyPair();
        String edJwt = CryptoPkiKit.signJwtEdDsa("{\"sub\":\"u2\"}", edKp.getPrivate());
        assertEquals("{\"sub\":\"u2\"}", CryptoPkiKit.verifyJwtEdDsa(edJwt, edKp.getPublic()).payloadJson());

        Clock fixed = Clock.fixed(Instant.ofEpochSecond(1_700_000_000L), ZoneOffset.UTC);
        assertTrue(CryptoPkiKit.validateJwtTemporalClaims(fixed, java.time.Duration.ofSeconds(30),
                1_700_000_100L, 1_699_999_900L, 1_699_999_900L).valid());

        assertTrue(CryptoPkiKit.jwtMatchesAudience(List.of("api-v1"), "api-v1"));
        assertTrue(CryptoPkiKit.jwtHasScope(List.of("orders:*"), "orders:read"));
    }

    @Test
    void batch6CryptoSkillsThroughFacade() {
        var pkce = CryptoPkiKit.generatePkceS256();
        assertTrue(CryptoPkiKit.verifyPkceS256(pkce.codeVerifier(), pkce.codeChallenge()));

        Clock fixed = Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC);
        var binder = CryptoPkiKit.newOAuth2StateNonceBinder("0123456789abcdef".getBytes(StandardCharsets.UTF_8), fixed);
        var bound = binder.issue("sess-1", java.time.Duration.ofMinutes(5));
        assertEquals(bound.nonce(), binder.verify(bound.stateToken(), "sess-1").nonce());

        var cache = CryptoPkiKit.newOAuth2IntrospectionCache(fixed, java.time.Duration.ofSeconds(60), java.time.Duration.ofSeconds(5), 16);
        var resp = cache.getOrIntrospect("tok-1", t -> new com.msp.crypto.introspection.OAuth2IntrospectionCache.IntrospectionResponse(
                true, "u1", "c1", Set.of("read"), fixed.instant().plusSeconds(30), java.util.Map.of()));
        assertTrue(resp.active());

        var saml = CryptoPkiKit.parseSamlAssertion(
                "<Assertion ID=\"_1\"><Issuer>https://idp</Issuer><Subject><NameID>bob</NameID></Subject></Assertion>");
        assertEquals("bob", saml.nameId());

        var store = CryptoPkiKit.newScopedApiKeyHashStore(fixed);
        var issued = store.issue("sk_live", Set.of("read"), fixed.instant().plusSeconds(3600));
        assertTrue(store.authenticate(issued.rawSecretKey(), "read").isPresent());
    }

    @Test
    void batch7CryptoSkillsThroughFacade() {
        byte[] raw = new byte[]{9, 8, 7};
        try (var g = CryptoPkiKit.guardByteSecret(raw)) {
            assertEquals(3, g.length());
        }
        assertEquals(0, raw[0]);

        var ring = CryptoPkiKit.newKeyVersionRingManager();
        ring.registerKey(1, com.msp.crypto.keyring.KeyVersionRingManager.generateAes256Key(), true);
        String enc = ring.encryptUtf8("hello");
        assertEquals("hello", ring.decryptUtf8(enc));

        byte[] key32 = "0123456789abcdef0123456789abcdef".getBytes(StandardCharsets.UTF_8);
        var fpe = CryptoPkiKit.newFormatPreservingFeistel(key32);
        String c = fpe.encryptDigits("4111222233334444", "t");
        assertEquals("4111222233334444", fpe.decryptDigits(c, "t"));

        var siv = CryptoPkiKit.newDeterministicSivToken(key32);
        String tok = siv.tokenize("bob@example.com", "users.email");
        assertEquals("bob@example.com", siv.detokenize(tok, "users.email"));

        var bi = CryptoPkiKit.newBlindIndexHmacBuilder(key32, 16);
        assertEquals(
                bi.buildIndex("users.email", "BOB@example.com", com.msp.crypto.blindindex.BlindIndexHmacBuilder.Normalizer.EMAIL_CANONICAL),
                bi.buildIndex("users.email", "bob+tag@example.com", com.msp.crypto.blindindex.BlindIndexHmacBuilder.Normalizer.EMAIL_CANONICAL));
    }

    @Test
    void batch8CryptoSkillsThroughFacade() {
        var breach = CryptoPkiKit.checkPasswordBreachRange("password", "1E4C9B93F3F0682250B6CF8331B7EE68FD8:10\n");
        assertTrue(breach.breached());

        assertTrue(CryptoPkiKit.newNistPasswordPolicyValidator().validate("correct-horse-battery-2026").valid());

        var codes = CryptoPkiKit.generateBackupRecoveryCodes(4, 4, 2);
        assertTrue(com.msp.crypto.recoverycodes.OtpBackupRecoveryCodes
                .verifyAndConsume(codes.plaintextCodes().get(0), codes.storedCodes()).matched());

        var dn = CryptoPkiKit.parseMtlsClientDn("CN=svc.prod,OU=Core,O=Acme,C=KR");
        assertEquals("svc.prod", dn.commonName().orElseThrow());

        String uri = CryptoPkiKit.buildJwkThumbprintUri(java.util.Map.of("kty", "OKP", "crv", "Ed25519", "x", "abc"));
        assertTrue(uri.startsWith("urn:ietf:params:oauth:jwk-thumbprint:sha-256:"));
    }

    @Test
    void batch9CryptoSkillsThroughFacade() {
        byte[] key = "0123456789abcdef0123456789abcdef".getBytes(StandardCharsets.UTF_8);
        String jws = CryptoPkiKit.signFlattenedJwsJsonHs256("{\"ok\":true}", key, "k1");
        assertTrue(com.msp.crypto.jwsjson.JwsJsonSerializationCodec.verifyAnyHs256(
                com.msp.crypto.jwsjson.JwsJsonSerializationCodec.parse(jws), key));

        var kp = CryptoPkiKit.generateEd25519KeyPair();
        String paseto = CryptoPkiKit.signPasetoV4Public("hi".getBytes(StandardCharsets.UTF_8), kp.getPrivate(), null, null);
        assertEquals("hi", com.msp.crypto.pasetov4.PasetoV4PublicCodec.verify(paseto, kp.getPublic(), null).payloadUtf8());

        Clock fixed = Clock.fixed(Instant.parse("2026-12-01T00:00:00Z"), ZoneOffset.UTC);
        var cookieGuard = CryptoPkiKit.newSignedCookieGuard(key, fixed);
        assertEquals("v1", cookieGuard.verifyAndExtract("c", cookieGuard.sign("c", "v1", java.time.Duration.ofMinutes(5))).orElseThrow());

        var urlGen = CryptoPkiKit.newSignedUrlGenerator(key, fixed);
        assertTrue(urlGen.verifyUrl(urlGen.signUrl("https://cdn.example.com/a", java.time.Duration.ofMinutes(5), null), null));

        var csrf = CryptoPkiKit.newCsrfDoubleSubmitGuard(key);
        String tok = csrf.issueToken("s1");
        assertTrue(csrf.verify("s1", tok, tok));
    }

    @Test
    void batch10CryptoSkillsThroughFacade() throws Exception {
        String armored = com.msp.crypto.pgparmor.PgpArmorBlockParser.encode(
                "PGP MESSAGE", java.util.Map.of(), "ok".getBytes(StandardCharsets.UTF_8), true);
        assertTrue(CryptoPkiKit.parsePgpArmor(armored).crcValid());
        assertEquals("Ed25519", CryptoPkiKit.resolveAsn1OidName("1.3.101.112").orElseThrow());

        java.security.KeyStore ks = java.security.KeyStore.getInstance("PKCS12");
        ks.load(null, "p".toCharArray());
        assertTrue(CryptoPkiKit.inspectKeystore(ks, java.time.Duration.ofDays(30), Clock.systemUTC()).isEmpty());

        assertEquals(com.msp.crypto.tlsaudit.TlsCipherSuiteAuditor.Grade.A,
                CryptoPkiKit.auditTlsCipherSuite("TLSv1.3", "TLS_AES_256_GCM_SHA384").grade());
        assertEquals(32, CryptoPkiKit.newReseedingRandomPool(10, 1024).nextHex(16).length());
    }
}
