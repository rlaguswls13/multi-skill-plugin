# 🔐 starter-crypto-pki

> **Crypto & PKI Starter Bundle — HKDF (RFC 5869), Shamir Secret Sharing GF(256), HOTP (RFC 4226), SHA-256 Merkle Tree Proofs, and Stripe-style Prefixed API Keys**

Zero-dependency Java 21 domain starter aggregating 10 single-purpose cryptography & PKI modules behind the unified `CryptoPkiKit` facade.

## Included Modules

### Batch 1 (Core Primitives)
- `skill-crypto-hkdf-sha256-kdf` — RFC 5869 HKDF-SHA256 & HKDF-SHA512 (`extract`, `expand`, `deriveKey`)
- `skill-crypto-shamir-secret-sharing` — Shamir's Secret Sharing `(t, n)` over GF(256) with Lagrange interpolation and portable share encoding
- `skill-crypto-hotp-rfc4226-generator` — RFC 4226 HMAC-SHA1/SHA256 counter-based HOTP generator & look-ahead window verifier
- `skill-crypto-merkle-tree-proof-builder` — SHA-256 domain-separated Merkle Tree builder and inclusion proof verifier
- `skill-crypto-api-key-prefixed-generator` — Stripe-style prefixed API key generator & offline constant-time checksum validator (`SHA256_TRUNCATED` / `CRC32`)

### Batch 2 (AEAD, Password Hashing, KMS Envelope & FIDO2)
- `skill-crypto-pbkdf2-tuned-hasher` — `PBKDF2WithHmacSHA512` password hasher with self-tuning iteration calibration, PHC string format (`$pbkdf2-sha512$i=...`), and constant-time verification
- `skill-crypto-aes-gcm-siv-lite` — Nonce-misuse-resistant deterministic AEAD (AES-GCM with HMAC-SHA256 synthetic IV)
- `skill-crypto-chacha20-poly1305-codec` — Java 21 JCE `ChaCha20-Poly1305` (RFC 8439) AEAD codec with 256-bit key, 96-bit nonce, optional AAD, and Base64 envelope
- `skill-crypto-envelope-encryption-kms` — DEK/KEK Envelope Encryption engine with per-record AES-256-GCM DEKs, pluggable `KeyWrappingProvider`, and zero-reencryption KEK rotation
- `skill-crypto-webauthn-cbor-attestation` — WebAuthn FIDO2 `AuthenticatorData` binary parser (`rpIdHash`, flags `UP/UV/BE/BS/AT/ED`, `signCount`, `attestedCredentialData`, CBOR extensions)

## Gradle Dependency
```groovy
dependencies {
    implementation 'com.msp:starter-crypto-pki:2.0.0'
}
```

### JitPack
```groovy
repositories {
    maven { url 'https://jitpack.io' }
}

dependencies {
    implementation 'com.github.rlaguswls13.multi-skill-plugin:starter-crypto-pki:2.0.0'
}
```

## Quick Start (`CryptoPkiKit`)
```java
import com.msp.crypto.apikey.ChecksumAlgorithm;
import com.msp.crypto.merkle.MerkleProof;
import com.msp.crypto.merkle.MerkleTree;
import com.msp.crypto.shamir.Share;
import com.msp.starter.cryptopki.CryptoPkiKit;

import java.nio.charset.StandardCharsets;
import java.util.List;

// 1. RFC 5869 HKDF-SHA256 Key Derivation
byte[] aesKey = CryptoPkiKit.hkdfSha256(
        "ikm-master-secret".getBytes(StandardCharsets.UTF_8),
        "tenant-salt".getBytes(StandardCharsets.UTF_8),
        "aes-256-gcm".getBytes(StandardCharsets.UTF_8),
        32);

// 2. Shamir's Secret Sharing (3-of-5) over GF(256)
List<Share> shares = CryptoPkiKit.splitSecret(aesKey, 3, 5);
String token0 = CryptoPkiKit.encodeShare(shares.get(0));
byte[] recovered = CryptoPkiKit.combineShares(List.of(
        CryptoPkiKit.decodeShare(token0), shares.get(2), shares.get(4)));

// 3. RFC 4226 Counter-Based HOTP
byte[] hotpSecret = "12345678901234567890".getBytes(StandardCharsets.US_ASCII);
String otp = CryptoPkiKit.generateHotp(hotpSecret, 0); // "755224"
var verification = CryptoPkiKit.verifyHotp(hotpSecret, 0, otp, 5); // valid=true, nextCounter=1

// 4. SHA-256 Merkle Tree & Inclusion Proof
MerkleTree tree = CryptoPkiKit.buildMerkleTree(List.of("tx-1", "tx-2", "tx-3", "tx-4"));
MerkleProof proof = tree.generateProof(2);
boolean included = CryptoPkiKit.verifyMerkleProof("tx-3", proof, tree.rootHex()); // true

// 5. Stripe-Style Prefixed API Key & Offline Checksum Validation
String apiKey = CryptoPkiKit.generateApiKey("sk_live");
boolean validKey = CryptoPkiKit.verifyApiKey(apiKey); // true
var validation = CryptoPkiKit.validateApiKey(apiKey, "sk_live", ChecksumAlgorithm.SHA256_TRUNCATED);

// 6. PBKDF2-HMAC-SHA512 Tuned Password Hasher (PHC Format)
var tuned = CryptoPkiKit.calibratePbkdf2(100); // target ~100ms on current CPU
String phcHash = CryptoPkiKit.hashPassword("MyStr0ngP@ss!", tuned.toConfig());
boolean passwordOk = CryptoPkiKit.verifyPassword("MyStr0ngP@ss!", phcHash);

// 7. AES-GCM-SIV-Lite Deterministic Nonce-Misuse-Resistant AEAD
String deterministicB64 = CryptoPkiKit.encryptAesGcmSivBase64(
        aesKey, "nonce-12byte".getBytes(StandardCharsets.US_ASCII),
        "alice@example.com".getBytes(StandardCharsets.UTF_8), "users.email".getBytes(StandardCharsets.UTF_8));

// 8. ChaCha20-Poly1305 AEAD Codec (RFC 8439)
byte[] chachaKey = CryptoPkiKit.generateChaCha20Key();
String chachaB64 = CryptoPkiKit.encryptChaCha20Base64(
        chachaKey, "stream-frame".getBytes(StandardCharsets.UTF_8), "hdr".getBytes(StandardCharsets.UTF_8));
byte[] chachaPlain = CryptoPkiKit.decryptChaCha20Base64(chachaKey, chachaB64, "hdr".getBytes(StandardCharsets.UTF_8));

// 9. DEK/KEK Envelope Encryption & Zero-Reencryption Key Rotation
var kms = CryptoPkiKit.createInMemoryKekProvider("kek-v1", InMemoryAesGcmKeyWrappingProvider.generateKek());
var envelope = CryptoPkiKit.envelopeEncrypt(kms, "pii-payload".getBytes(StandardCharsets.UTF_8), null);
kms.rotateActiveKey("kek-v2", InMemoryAesGcmKeyWrappingProvider.generateKek());
var rotated = CryptoPkiKit.envelopeRewrap(kms, envelope);

// 10. WebAuthn FIDO2 AuthenticatorData Binary Parser
var authData = CryptoPkiKit.parseWebAuthnAuthenticatorDataBase64Url(base64UrlAuthData);
boolean rpMatch = authData.matchesRpId("login.example.com");
```

## Standalone JAR Extraction Guide
Each skill can also be built and dropped into any Java 21 project as a standalone zero-dependency `.jar`:
```powershell
.\gradlew.bat :modules:skill-crypto-hkdf-sha256-kdf:jar
.\gradlew.bat :modules:skill-crypto-shamir-secret-sharing:jar
.\gradlew.bat :modules:skill-crypto-hotp-rfc4226-generator:jar
.\gradlew.bat :modules:skill-crypto-merkle-tree-proof-builder:jar
.\gradlew.bat :modules:skill-crypto-api-key-prefixed-generator:jar
.\gradlew.bat :modules:skill-crypto-pbkdf2-tuned-hasher:jar
.\gradlew.bat :modules:skill-crypto-aes-gcm-siv-lite:jar
.\gradlew.bat :modules:skill-crypto-chacha20-poly1305-codec:jar
.\gradlew.bat :modules:skill-crypto-envelope-encryption-kms:jar
.\gradlew.bat :modules:skill-crypto-webauthn-cbor-attestation:jar
```
Built JAR artifacts are placed under `modules/<skill-name>/build/libs/<skill-name>-2.0.0.jar`.
