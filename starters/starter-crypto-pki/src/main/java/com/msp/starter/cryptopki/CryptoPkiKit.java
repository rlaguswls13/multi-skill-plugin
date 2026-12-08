package com.msp.starter.cryptopki;

import com.msp.crypto.apikey.ApiKeyValidationResult;
import com.msp.crypto.apikey.ChecksumAlgorithm;
import com.msp.crypto.apikey.ParsedApiKey;
import com.msp.crypto.apikey.PrefixedApiKeyGenerator;
import com.msp.crypto.hkdf.Hkdf;
import com.msp.crypto.hotp.HotpAlgorithm;
import com.msp.crypto.hotp.HotpConfig;
import com.msp.crypto.hotp.HotpGenerator;
import com.msp.crypto.hotp.HotpVerificationResult;
import com.msp.crypto.merkle.MerkleProof;
import com.msp.crypto.merkle.MerkleTree;
import com.msp.crypto.shamir.ShamirSecretSharing;
import com.msp.crypto.shamir.Share;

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
}
