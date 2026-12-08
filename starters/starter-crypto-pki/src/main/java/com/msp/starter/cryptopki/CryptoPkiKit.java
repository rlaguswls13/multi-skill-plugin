package com.msp.starter.cryptopki;

import com.msp.crypto.aesgcmsiv.AesGcmSivCiphertext;
import com.msp.crypto.aesgcmsiv.AesGcmSivLite;
import com.msp.crypto.apikey.ApiKeyValidationResult;
import com.msp.crypto.apikey.ChecksumAlgorithm;
import com.msp.crypto.apikey.ParsedApiKey;
import com.msp.crypto.apikey.PrefixedApiKeyGenerator;
import com.msp.crypto.chacha20.ChaCha20Envelope;
import com.msp.crypto.chacha20.ChaCha20Poly1305Codec;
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
import com.msp.crypto.shamir.ShamirSecretSharing;
import com.msp.crypto.shamir.Share;
import com.msp.crypto.webauthn.AuthenticatorData;
import com.msp.crypto.webauthn.AuthenticatorDataParser;

import java.security.GeneralSecurityException;
import java.util.List;
import java.util.Optional;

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
}
