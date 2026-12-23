package com.msp.starter.cryptopki;

import com.msp.crypto.aesgcmsiv.AesGcmSivCiphertext;
import com.msp.crypto.aesgcmsiv.AesGcmSivLite;
import com.msp.crypto.apikey.ApiKeyValidationResult;
import com.msp.crypto.apikey.ChecksumAlgorithm;
import com.msp.crypto.apikey.ParsedApiKey;
import com.msp.crypto.apikey.PrefixedApiKeyGenerator;
import com.msp.crypto.chacha20.ChaCha20Envelope;
import com.msp.crypto.chacha20.ChaCha20Poly1305Codec;
import com.msp.crypto.csr.Pkcs10Csr;
import com.msp.crypto.csr.Pkcs10CsrBuilder;
import com.msp.crypto.envelope.EncryptedEnvelope;
import com.msp.crypto.envelope.EnvelopeEncryptionEngine;
import com.msp.crypto.envelope.InMemoryAesGcmKeyWrappingProvider;
import com.msp.crypto.envelope.KeyWrappingProvider;
import com.msp.crypto.hkdf.Hkdf;
import com.msp.crypto.hotp.HotpAlgorithm;
import com.msp.crypto.hotp.HotpConfig;
import com.msp.crypto.hotp.HotpGenerator;
import com.msp.crypto.hotp.HotpVerificationResult;
import com.msp.crypto.merkle.MerkleProof;
import com.msp.crypto.merkle.MerkleTree;
import com.msp.crypto.pbkdf2.Pbkdf2CalibrationResult;
import com.msp.crypto.pbkdf2.Pbkdf2Config;
import com.msp.crypto.pbkdf2.Pbkdf2TunedHasher;
import com.msp.crypto.pemconv.PemBlock;
import com.msp.crypto.pemconv.PemPkcsConverter;
import com.msp.crypto.shamir.ShamirSecretSharing;
import com.msp.crypto.shamir.Share;
import com.msp.crypto.sshkey.SshAuthorizedKey;
import com.msp.crypto.sshkey.SshAuthorizedKeyParser;
import com.msp.crypto.webauthn.AuthenticatorData;
import com.msp.crypto.webauthn.AuthenticatorDataParser;
import com.msp.crypto.x509chain.ChainVerificationResult;
import com.msp.crypto.x509chain.X509ChainVerifier;
import com.msp.crypto.x509san.ExtractedSans;
import com.msp.crypto.x509san.X509SanExtractor;

import java.security.GeneralSecurityException;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.cert.X509Certificate;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Clock;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Unified Facade Kit for {@code starter-crypto-pki}.
 * Aggregates HKDF (RFC 5869), Shamir's Secret Sharing GF(256), HOTP (RFC 4226),
 * SHA-256 Merkle Tree Proofs, and Stripe-style Prefixed API Keys with zero 3rd-party dependencies.
 */
public final class CryptoPkiKit {

    private CryptoPkiKit() {
    }

    // -------------------------------------------------------------------------
    // 1. RFC 5869 HKDF (SHA-256 & SHA-512)
    // -------------------------------------------------------------------------

    public static byte[] hkdfExtractSha256(byte[] salt, byte[] ikm) {
        return Hkdf.sha256().extract(salt, ikm);
    }

    public static byte[] hkdfExpandSha256(byte[] prk, byte[] info, int length) {
        return Hkdf.sha256().expand(prk, info, length);
    }

    public static byte[] hkdfSha256(byte[] ikm, byte[] salt, byte[] info, int length) {
        return Hkdf.sha256().deriveKey(ikm, salt, info, length);
    }

    public static String hkdfSha256Hex(byte[] ikm, byte[] salt, byte[] info, int length) {
        return Hkdf.sha256().deriveKeyHex(ikm, salt, info, length);
    }

    public static byte[] hkdfSha512(byte[] ikm, byte[] salt, byte[] info, int length) {
        return Hkdf.sha512().deriveKey(ikm, salt, info, length);
    }

    // -------------------------------------------------------------------------
    // 2. Shamir's Secret Sharing (t, n) over GF(256)
    // -------------------------------------------------------------------------

    public static List<Share> splitSecret(byte[] secret, int threshold, int totalShares) {
        return ShamirSecretSharing.split(secret, threshold, totalShares);
    }

    public static byte[] combineShares(List<Share> shares) {
        return ShamirSecretSharing.combine(shares);
    }

    public static String encodeShare(Share share) {
        return share.encode();
    }

    public static Share decodeShare(String encodedShare) {
        return Share.decode(encodedShare);
    }

    // -------------------------------------------------------------------------
    // 3. RFC 4226 Counter-Based HOTP
    // -------------------------------------------------------------------------

    public static String generateHotp(byte[] secret, long counter) {
        return HotpGenerator.generate(secret, counter);
    }

    public static String generateHotp(byte[] secret, long counter, int digits, HotpAlgorithm algorithm) {
        return HotpGenerator.generate(secret, counter, digits, algorithm);
    }

    public static HotpVerificationResult verifyHotp(
            byte[] secret, long currentCounter, String code, int lookAheadWindow) {
        return HotpGenerator.verify(secret, currentCounter, code, lookAheadWindow);
    }

    public static HotpVerificationResult verifyHotp(
            byte[] secret, long currentCounter, String code, int lookAheadWindow, HotpConfig config) {
        return HotpGenerator.verify(secret, currentCounter, code, lookAheadWindow, config);
    }

    // -------------------------------------------------------------------------
    // 4. SHA-256 Merkle Tree & Inclusion Proofs
    // -------------------------------------------------------------------------

    public static MerkleTree buildMerkleTree(List<String> leaves) {
        return MerkleTree.fromStrings(leaves);
    }

    public static MerkleTree buildMerkleTreeFromBytes(List<byte[]> leaves) {
        return MerkleTree.fromBytes(leaves);
    }

    public static boolean verifyMerkleProof(String leafData, MerkleProof proof, String expectedRootHex) {
        return MerkleTree.verifyProof(leafData, proof, expectedRootHex);
    }

    public static boolean verifyMerkleProof(byte[] leafData, MerkleProof proof, String expectedRootHex) {
        return MerkleTree.verifyProof(leafData, proof, expectedRootHex);
    }

    // -------------------------------------------------------------------------
    // 5. Stripe-Style Prefixed API Keys & Offline Checksum Validation
    // -------------------------------------------------------------------------

    public static String generateApiKey(String prefix) {
        return PrefixedApiKeyGenerator.generate(prefix);
    }

    public static String generateApiKey(String prefix, int randomLength, ChecksumAlgorithm algorithm) {
        return PrefixedApiKeyGenerator.generate(prefix, randomLength, algorithm);
    }

    public static boolean verifyApiKey(String apiKey) {
        return PrefixedApiKeyGenerator.verify(apiKey);
    }

    public static boolean verifyApiKey(String apiKey, ChecksumAlgorithm algorithm) {
        return PrefixedApiKeyGenerator.verify(apiKey, algorithm);
    }

    public static ApiKeyValidationResult validateApiKey(
            String apiKey, String expectedPrefix, ChecksumAlgorithm algorithm) {
        return PrefixedApiKeyGenerator.validate(apiKey, expectedPrefix, algorithm);
    }

    public static Optional<ParsedApiKey> parseApiKey(String apiKey) {
        return PrefixedApiKeyGenerator.parse(apiKey);
    }

    // -------------------------------------------------------------------------
    // 6. PBKDF2-HMAC-SHA512 Tuned Password Hasher (PHC Format)
    // -------------------------------------------------------------------------

    public static String hashPassword(String password) {
        return Pbkdf2TunedHasher.hash(password);
    }

    public static String hashPassword(String password, Pbkdf2Config config) {
        return Pbkdf2TunedHasher.hash(password, config);
    }

    public static boolean verifyPassword(String password, String phcHash) {
        return Pbkdf2TunedHasher.verify(password, phcHash);
    }

    public static Pbkdf2CalibrationResult calibratePbkdf2(long targetMillis) {
        return Pbkdf2TunedHasher.calibrate(targetMillis);
    }

    public static boolean passwordNeedsRehash(String phcHash, int minIterations) {
        return Pbkdf2TunedHasher.needsRehash(phcHash, minIterations);
    }

    // -------------------------------------------------------------------------
    // 7. AES-GCM-SIV-Lite Deterministic Nonce-Misuse-Resistant AEAD
    // -------------------------------------------------------------------------

    public static AesGcmSivCiphertext encryptAesGcmSiv(byte[] key, byte[] nonce, byte[] plaintext, byte[] aad)
            throws GeneralSecurityException {
        return AesGcmSivLite.encrypt(key, nonce, plaintext, aad);
    }

    public static byte[] decryptAesGcmSiv(byte[] key, byte[] nonce, AesGcmSivCiphertext sealed, byte[] aad)
            throws GeneralSecurityException {
        return AesGcmSivLite.decrypt(key, nonce, sealed, aad);
    }

    public static String encryptAesGcmSivBase64(byte[] key, byte[] nonce, byte[] plaintext, byte[] aad)
            throws GeneralSecurityException {
        return AesGcmSivLite.encryptToBase64(key, nonce, plaintext, aad);
    }

    public static byte[] decryptAesGcmSivBase64(byte[] key, byte[] nonce, String base64, byte[] aad)
            throws GeneralSecurityException {
        return AesGcmSivLite.decryptFromBase64(key, nonce, base64, aad);
    }

    // -------------------------------------------------------------------------
    // 8. ChaCha20-Poly1305 AEAD Codec (RFC 8439)
    // -------------------------------------------------------------------------

    public static byte[] generateChaCha20Key() {
        return ChaCha20Poly1305Codec.generateKey();
    }

    public static ChaCha20Envelope encryptChaCha20(byte[] key, byte[] plaintext, byte[] aad)
            throws GeneralSecurityException {
        return ChaCha20Poly1305Codec.encryptEnvelope(key, plaintext, aad);
    }

    public static byte[] decryptChaCha20(byte[] key, ChaCha20Envelope envelope, byte[] aad)
            throws GeneralSecurityException {
        return ChaCha20Poly1305Codec.decryptEnvelope(key, envelope, aad);
    }

    public static String encryptChaCha20Base64(byte[] key, byte[] plaintext, byte[] aad)
            throws GeneralSecurityException {
        return ChaCha20Poly1305Codec.encryptToBase64(key, plaintext, aad);
    }

    public static byte[] decryptChaCha20Base64(byte[] key, String base64Envelope, byte[] aad)
            throws GeneralSecurityException {
        return ChaCha20Poly1305Codec.decryptFromBase64(key, base64Envelope, aad);
    }

    // -------------------------------------------------------------------------
    // 9. DEK/KEK Envelope Encryption Engine
    // -------------------------------------------------------------------------

    public static InMemoryAesGcmKeyWrappingProvider createInMemoryKekProvider(String initialKeyId, byte[] initialKek) {
        return new InMemoryAesGcmKeyWrappingProvider(initialKeyId, initialKek);
    }

    public static EnvelopeEncryptionEngine createEnvelopeEngine(KeyWrappingProvider provider) {
        return new EnvelopeEncryptionEngine(provider);
    }

    public static EncryptedEnvelope envelopeEncrypt(KeyWrappingProvider provider, byte[] plaintext, byte[] aad)
            throws GeneralSecurityException {
        return new EnvelopeEncryptionEngine(provider).encrypt(plaintext, aad);
    }

    public static byte[] envelopeDecrypt(KeyWrappingProvider provider, EncryptedEnvelope envelope, byte[] aad)
            throws GeneralSecurityException {
        return new EnvelopeEncryptionEngine(provider).decrypt(envelope, aad);
    }

    public static EncryptedEnvelope envelopeRewrap(KeyWrappingProvider provider, EncryptedEnvelope envelope)
            throws GeneralSecurityException {
        return new EnvelopeEncryptionEngine(provider).rewrap(envelope);
    }

    // -------------------------------------------------------------------------
    // 10. WebAuthn FIDO2 AuthenticatorData Binary Parser
    // -------------------------------------------------------------------------

    public static AuthenticatorData parseWebAuthnAuthenticatorData(byte[] authData) {
        return AuthenticatorDataParser.parse(authData);
    }

    public static AuthenticatorData parseWebAuthnAuthenticatorDataBase64Url(String base64UrlAuthData) {
        return AuthenticatorDataParser.parseBase64Url(base64UrlAuthData);
    }

    // -------------------------------------------------------------------------
    // 11. PEM/DER PKCS#1 <-> PKCS#8 Converter
    // -------------------------------------------------------------------------

    public static String pkcs1PrivatePemToPkcs8Pem(String pkcs1Pem) {
        return PemPkcsConverter.pkcs1PrivatePemToPkcs8Pem(pkcs1Pem);
    }

    public static String pkcs8PrivatePemToPkcs1Pem(String pkcs8Pem) {
        return PemPkcsConverter.pkcs8PrivatePemToPkcs1Pem(pkcs8Pem);
    }

    public static String pkcs1PublicPemToPkcs8Pem(String pkcs1PublicPem) {
        return PemPkcsConverter.pkcs1PublicPemToPkcs8Pem(pkcs1PublicPem);
    }

    public static String pkcs8PublicPemToPkcs1Pem(String spkiPem) {
        return PemPkcsConverter.pkcs8PublicPemToPkcs1Pem(spkiPem);
    }

    public static String toPkcs1Pem(RSAPrivateKey privateKey) {
        return PemPkcsConverter.toPkcs1Pem(privateKey);
    }

    public static String toPkcs1Pem(RSAPublicKey publicKey) {
        return PemPkcsConverter.toPkcs1Pem(publicKey);
    }

    public static PrivateKey parsePemPrivateKey(String pem) throws GeneralSecurityException {
        return PemPkcsConverter.parsePrivateKey(pem);
    }

    public static PublicKey parsePemPublicKey(String pem) throws GeneralSecurityException {
        return PemPkcsConverter.parsePublicKey(pem);
    }

    public static PemBlock decodePem(String pem) {
        return PemPkcsConverter.decodePem(pem);
    }

    // -------------------------------------------------------------------------
    // 12. PKCS#10 X.509 Certificate Signing Request (CSR) Builder
    // -------------------------------------------------------------------------

    public static Pkcs10CsrBuilder csrBuilder() {
        return Pkcs10CsrBuilder.builder();
    }

    public static boolean verifyCsrDer(byte[] csrDer) {
        return Pkcs10CsrBuilder.verify(csrDer);
    }

    public static boolean verifyCsrPem(String csrPem) {
        return Pkcs10CsrBuilder.verifyPem(csrPem);
    }

    // -------------------------------------------------------------------------
    // 13. X.509 Certificate Chain Orderer & Verifier
    // -------------------------------------------------------------------------

    public static List<X509Certificate> orderX509Chain(List<X509Certificate> certificates) {
        return new X509ChainVerifier().orderChain(certificates);
    }

    public static ChainVerificationResult verifyX509Chain(
            List<X509Certificate> chain, Set<X509Certificate> trustAnchors, String expectedHostname) {
        return new X509ChainVerifier().verify(chain, trustAnchors, expectedHostname);
    }

    public static ChainVerificationResult verifyX509Chain(
            List<X509Certificate> chain, Set<X509Certificate> trustAnchors, String expectedHostname, Clock clock) {
        return new X509ChainVerifier(clock).verify(chain, trustAnchors, expectedHostname);
    }

    // -------------------------------------------------------------------------
    // 14. X.509 Subject Alternative Name (SAN) Extractor & RFC 6125 Matcher
    // -------------------------------------------------------------------------

    public static ExtractedSans extractX509Sans(X509Certificate certificate) {
        return X509SanExtractor.extract(certificate);
    }

    public static boolean matchesX509Hostname(X509Certificate certificate, String hostname) {
        return X509SanExtractor.matchesHostname(certificate, hostname);
    }

    public static boolean matchesRfc6125Pattern(String pattern, String hostname) {
        return X509SanExtractor.matchesRfc6125Pattern(pattern, hostname);
    }

    // -------------------------------------------------------------------------
    // 15. OpenSSH authorized_keys Parser & Fingerprint Calculator
    // -------------------------------------------------------------------------

    public static Optional<SshAuthorizedKey> parseSshAuthorizedKey(String line) {
        return SshAuthorizedKeyParser.parseLine(line);
    }

    public static List<SshAuthorizedKey> parseSshAuthorizedKeysFile(String content) {
        return SshAuthorizedKeyParser.parseFile(content);
    }

    public static PublicKey sshKeyToPublicKey(SshAuthorizedKey key) throws GeneralSecurityException {
        return SshAuthorizedKeyParser.toPublicKey(key);
    }

    public static String formatSshPublicKey(PublicKey publicKey, String comment) {
        return SshAuthorizedKeyParser.formatPublicKey(publicKey, comment);
    }

    // -------------------------------------------------------------------------
    // 16. Ed25519 Signature Lite (Batch 4)
    // -------------------------------------------------------------------------

    public static java.security.KeyPair generateEd25519KeyPair() {
        return com.msp.crypto.ed25519.Ed25519SignatureLite.generateKeyPair();
    }

    public static String signEd25519Base64Url(String message, PrivateKey privateKey) {
        return com.msp.crypto.ed25519.Ed25519SignatureLite.signBase64Url(message, privateKey);
    }

    public static boolean verifyEd25519Base64Url(String message, String signature, PublicKey publicKey) {
        return com.msp.crypto.ed25519.Ed25519SignatureLite.verifyBase64Url(message, signature, publicKey);
    }

    // -------------------------------------------------------------------------
    // 17. ECDSA DER <-> IEEE P1363 Converter (Batch 4)
    // -------------------------------------------------------------------------

    public static byte[] ecdsaDerToP1363(byte[] der, com.msp.crypto.ecdsaconv.EcdsaSignatureConverter.Curve curve) {
        return com.msp.crypto.ecdsaconv.EcdsaSignatureConverter.derToP1363(der, curve);
    }

    public static byte[] ecdsaP1363ToDer(byte[] p1363) {
        return com.msp.crypto.ecdsaconv.EcdsaSignatureConverter.p1363ToDer(p1363);
    }

    // -------------------------------------------------------------------------
    // 18. HMAC Canonical HTTP Request Signer (Batch 4)
    // -------------------------------------------------------------------------

    public static com.msp.crypto.hmacreq.HmacRequestSigner newHmacRequestSigner(String secretKey) {
        return new com.msp.crypto.hmacreq.HmacRequestSigner(secretKey);
    }

    // -------------------------------------------------------------------------
    // 19. Timing-Safe Comparator (Batch 4)
    // -------------------------------------------------------------------------

    public static boolean timingSafeEquals(byte[] a, byte[] b) {
        return com.msp.crypto.timingsafe.TimingSafeComparator.equals(a, b);
    }

    public static boolean timingSafeEqualsUtf8(String a, String b) {
        return com.msp.crypto.timingsafe.TimingSafeComparator.equalsUtf8(a, b);
    }

    // -------------------------------------------------------------------------
    // 20. RFC 7693 BLAKE2b Digest (Batch 4)
    // -------------------------------------------------------------------------

    public static String blake2b512Hex(String utf8) {
        return com.msp.crypto.blake2b.Blake2bDigest.hash512Hex(utf8);
    }

    public static byte[] blake2bHash(byte[] data, int digestLength, byte[] key) {
        return com.msp.crypto.blake2b.Blake2bDigest.hash(data, digestLength, key);
    }

    // -------------------------------------------------------------------------
    // 21. SipHash-2-4 PRF (Batch 5)
    // -------------------------------------------------------------------------

    public static long sipHash24(byte[] key16, byte[] input) {
        return com.msp.crypto.siphash24.SipHash24.hash(key16, input);
    }

    // -------------------------------------------------------------------------
    // 22. ECDSA ES256/ES384 JWT Signer (Batch 5)
    // -------------------------------------------------------------------------

    public static String signJwtEcdsa(String payloadJson, PrivateKey privateKey,
                                      com.msp.crypto.jwtecdsa.JwtEcdsaSigner.Algorithm algorithm) {
        return com.msp.crypto.jwtecdsa.JwtEcdsaSigner.sign(payloadJson, privateKey, algorithm);
    }

    public static com.msp.crypto.jwtecdsa.JwtEcdsaSigner.VerifiedJwt verifyJwtEcdsa(
            String jwt, PublicKey publicKey, com.msp.crypto.jwtecdsa.JwtEcdsaSigner.Algorithm algorithm) {
        return com.msp.crypto.jwtecdsa.JwtEcdsaSigner.verify(jwt, publicKey, algorithm);
    }

    // -------------------------------------------------------------------------
    // 23. EdDSA (Ed25519) JWT Signer (Batch 5)
    // -------------------------------------------------------------------------

    public static String signJwtEdDsa(String payloadJson, PrivateKey privateKey) {
        return com.msp.crypto.jwteddsa.JwtEdDsaSigner.sign(payloadJson, privateKey);
    }

    public static com.msp.crypto.jwteddsa.JwtEdDsaSigner.VerifiedEdJwt verifyJwtEdDsa(String jwt, PublicKey publicKey) {
        return com.msp.crypto.jwteddsa.JwtEdDsaSigner.verify(jwt, publicKey);
    }

    // -------------------------------------------------------------------------
    // 24. JWT Leeway Clock Validator (Batch 5)
    // -------------------------------------------------------------------------

    public static com.msp.crypto.jwtleeway.JwtLeewayClockValidator.ValidationResult validateJwtTemporalClaims(
            Clock clock, java.time.Duration leeway, Long exp, Long nbf, Long iat) {
        return new com.msp.crypto.jwtleeway.JwtLeewayClockValidator(clock, leeway, null, true)
                .validate(new com.msp.crypto.jwtleeway.JwtLeewayClockValidator.TemporalClaims(exp, nbf, iat));
    }

    // -------------------------------------------------------------------------
    // 25. JWT Audience & Hierarchical Scope Matcher (Batch 5)
    // -------------------------------------------------------------------------

    public static boolean jwtMatchesAudience(java.util.Collection<String> tokenAudiences, String requiredAudience) {
        return com.msp.crypto.jwtaudscope.JwtAudienceScopeMatcher.matchesAudience(tokenAudiences, requiredAudience);
    }

    public static boolean jwtHasScope(java.util.Collection<String> grantedScopes, String requiredScope) {
        return com.msp.crypto.jwtaudscope.JwtAudienceScopeMatcher.hasScope(grantedScopes, requiredScope);
    }

    // -------------------------------------------------------------------------
    // 26. OAuth2 PKCE S256 Verifier (Batch 6)
    // -------------------------------------------------------------------------

    public static com.msp.crypto.pkce.OAuth2PkceVerifier.PkcePair generatePkceS256() {
        return com.msp.crypto.pkce.OAuth2PkceVerifier.generateS256();
    }

    public static boolean verifyPkceS256(String codeVerifier, String codeChallenge) {
        return com.msp.crypto.pkce.OAuth2PkceVerifier.verify(
                codeVerifier, codeChallenge, com.msp.crypto.pkce.OAuth2PkceVerifier.Method.S256);
    }

    // -------------------------------------------------------------------------
    // 27. OAuth2 State & Nonce Binder (Batch 6)
    // -------------------------------------------------------------------------

    public static com.msp.crypto.statenonce.OAuth2StateNonceBinder newOAuth2StateNonceBinder(byte[] secretKey, Clock clock) {
        return new com.msp.crypto.statenonce.OAuth2StateNonceBinder(secretKey, clock);
    }

    // -------------------------------------------------------------------------
    // 28. OAuth2 Introspection Cache (Batch 6)
    // -------------------------------------------------------------------------

    public static com.msp.crypto.introspection.OAuth2IntrospectionCache newOAuth2IntrospectionCache(
            Clock clock, java.time.Duration maxPositiveTtl, java.time.Duration negativeTtl, int maxEntries) {
        return new com.msp.crypto.introspection.OAuth2IntrospectionCache(clock, maxPositiveTtl, negativeTtl, maxEntries);
    }

    // -------------------------------------------------------------------------
    // 29. SAML 2.0 Assertion XML Parser (Batch 6)
    // -------------------------------------------------------------------------

    public static com.msp.crypto.saml.SamlAssertionXmlParser.SamlAssertion parseSamlAssertion(String xml) {
        return com.msp.crypto.saml.SamlAssertionXmlParser.parse(xml);
    }

    // -------------------------------------------------------------------------
    // 30. Scoped API Key Hash Store (Batch 6)
    // -------------------------------------------------------------------------

    public static com.msp.crypto.scopedapikey.ScopedApiKeyHashStore newScopedApiKeyHashStore(Clock clock) {
        return new com.msp.crypto.scopedapikey.ScopedApiKeyHashStore(clock);
    }

    // -------------------------------------------------------------------------
    // 31. Secret Zeroizer Guard (Batch 7)
    // -------------------------------------------------------------------------

    public static com.msp.crypto.zeroizer.SecretZeroizerGuard.ByteSecret guardByteSecret(byte[] secret) {
        return com.msp.crypto.zeroizer.SecretZeroizerGuard.ByteSecret.wrap(secret);
    }

    // -------------------------------------------------------------------------
    // 32. Key Version Ring Manager (Batch 7)
    // -------------------------------------------------------------------------

    public static com.msp.crypto.keyring.KeyVersionRingManager newKeyVersionRingManager() {
        return new com.msp.crypto.keyring.KeyVersionRingManager();
    }

    // -------------------------------------------------------------------------
    // 33. Format-Preserving Feistel Encryption (Batch 7)
    // -------------------------------------------------------------------------

    public static com.msp.crypto.fpe.FormatPreservingFeistel newFormatPreservingFeistel(byte[] key) {
        return new com.msp.crypto.fpe.FormatPreservingFeistel(key);
    }

    // -------------------------------------------------------------------------
    // 34. Deterministic SIV Tokenization (Batch 7)
    // -------------------------------------------------------------------------

    public static com.msp.crypto.sivtoken.DeterministicSivToken newDeterministicSivToken(byte[] masterKey) {
        return new com.msp.crypto.sivtoken.DeterministicSivToken(masterKey);
    }

    // -------------------------------------------------------------------------
    // 35. Blind Index HMAC Builder (Batch 7)
    // -------------------------------------------------------------------------

    public static com.msp.crypto.blindindex.BlindIndexHmacBuilder newBlindIndexHmacBuilder(byte[] indexKey, int outputBytes) {
        return new com.msp.crypto.blindindex.BlindIndexHmacBuilder(indexKey, outputBytes);
    }

    // -------------------------------------------------------------------------
    // 36–40. Batch 8 Expansion
    // -------------------------------------------------------------------------

    public static com.msp.crypto.kanonymity.PasswordBreachKAnonymity.BreachCheckResult checkPasswordBreachRange(
            String password, String hibpRangeResponseBody) {
        return com.msp.crypto.kanonymity.PasswordBreachKAnonymity.matchRangeResponse(password, hibpRangeResponseBody);
    }

    public static com.msp.crypto.pwdpolicy.PasswordPolicyValidator newNistPasswordPolicyValidator() {
        return new com.msp.crypto.pwdpolicy.PasswordPolicyValidator(
                com.msp.crypto.pwdpolicy.PasswordPolicyValidator.Policy.nistRecommended());
    }

    public static com.msp.crypto.recoverycodes.OtpBackupRecoveryCodes.GeneratedBatch generateBackupRecoveryCodes(
            int count, int groupLength, int groups) {
        return com.msp.crypto.recoverycodes.OtpBackupRecoveryCodes.generateBatch(count, groupLength, groups);
    }

    public static com.msp.crypto.mtlsdn.MtlsClientDnExtractor.ClientIdentity parseMtlsClientDn(String rfc2253Dn) {
        return com.msp.crypto.mtlsdn.MtlsClientDnExtractor.parseDn(rfc2253Dn);
    }

    public static String buildJwkThumbprintUri(java.util.Map<String, String> jwkMembers) {
        return com.msp.crypto.jwkuri.JwkThumbprintUriBuilder.buildSha256Uri(jwkMembers);
    }

    // -------------------------------------------------------------------------
    // 41–45. Batch 9 Expansion
    // -------------------------------------------------------------------------

    public static String signFlattenedJwsJsonHs256(String payloadUtf8, byte[] secretKey, String kid) {
        return com.msp.crypto.jwsjson.JwsJsonSerializationCodec.signFlattenedHs256(payloadUtf8, secretKey, kid);
    }

    public static String signPasetoV4Public(byte[] payload, PrivateKey privateKey, byte[] footer, byte[] implicitAssertion) {
        return com.msp.crypto.pasetov4.PasetoV4PublicCodec.sign(payload, privateKey, footer, implicitAssertion);
    }

    public static com.msp.crypto.signedcookie.SignedCookieTamperGuard newSignedCookieGuard(byte[] secretKey, Clock clock) {
        return new com.msp.crypto.signedcookie.SignedCookieTamperGuard(secretKey, clock);
    }

    public static com.msp.crypto.signedurl.SignedUrlExpiryGenerator newSignedUrlGenerator(byte[] secretKey, Clock clock) {
        return new com.msp.crypto.signedurl.SignedUrlExpiryGenerator(secretKey, clock);
    }

    public static com.msp.crypto.csrf.CsrfDoubleSubmitTokenGuard newCsrfDoubleSubmitGuard(byte[] secretKey) {
        return new com.msp.crypto.csrf.CsrfDoubleSubmitTokenGuard(secretKey);
    }

    // -------------------------------------------------------------------------
    // 46–50. Batch 10 Expansion (Final — 50 Modules Complete)
    // -------------------------------------------------------------------------

    public static com.msp.crypto.pgparmor.PgpArmorBlockParser.ArmorBlock parsePgpArmor(String armorText) {
        return com.msp.crypto.pgparmor.PgpArmorBlockParser.parse(armorText);
    }

    public static Optional<String> resolveAsn1OidName(String oid) {
        return com.msp.crypto.oidreg.Asn1OidRegistryResolver.resolveName(oid);
    }

    public static List<com.msp.crypto.ksinspect.KeystoreCertificateInspector.CertAuditEntry> inspectKeystore(
            java.security.KeyStore keyStore, java.time.Duration warnWindow, Clock clock) {
        return com.msp.crypto.ksinspect.KeystoreCertificateInspector.inspect(keyStore, warnWindow, clock);
    }

    public static com.msp.crypto.tlsaudit.TlsCipherSuiteAuditor.AuditReport auditTlsCipherSuite(
            String protocol, String cipherSuite) {
        return com.msp.crypto.tlsaudit.TlsCipherSuiteAuditor.audit(protocol, cipherSuite);
    }

    public static com.msp.crypto.drbg.ReseedingSecureRandomPool newReseedingRandomPool(
            long maxCallsBeforeReseed, long maxBytesBeforeReseed) {
        return new com.msp.crypto.drbg.ReseedingSecureRandomPool(maxCallsBeforeReseed, maxBytesBeforeReseed);
    }
}
