# 🔐 starter-crypto-pki

> **Crypto & PKI Starter Bundle — HKDF (RFC 5869), Shamir Secret Sharing GF(256), HOTP (RFC 4226), SHA-256 Merkle Tree Proofs, and Stripe-style Prefixed API Keys**

Zero-dependency Java 21 domain starter aggregating 15 single-purpose cryptography & PKI modules behind the unified `CryptoPkiKit` facade.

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

### Batch 3 (PKI, X.509, CSR, PEM & OpenSSH)
- `skill-crypto-pem-pkcs1-pkcs8-converter` — PEM/DER PKCS#1 (`RSA PRIVATE KEY` / `RSA PUBLIC KEY`) <-> PKCS#8 / SPKI (`PRIVATE KEY` / `PUBLIC KEY`) ASN.1 DER wrapper/unwrapper and `KeyFactory` parser
- `skill-crypto-csr-pkcs10-builder` — Pure Java RFC 2986 PKCS#10 X.509 CSR DER/PEM builder (`CN/O/OU/C/L/ST`, SAN DNS/IP extensions) with RSA/EC signing and signature self-verifier
- `skill-crypto-x509-chain-verifier` — X.509 certificate chain orderer & verifier with injectable `Clock`, `BasicConstraints (CA:true)`, pathLen, cryptographic signature checks, and hostname/SAN matching
- `skill-crypto-x509-san-extractor` — X.509 Subject Alternative Name extractor (`DNS`, `IP`, `URI`, `EMAIL`, `CN` fallback) and strict RFC 6125 wildcard hostname matcher
- `skill-crypto-ssh-authorized-key-parser` — OpenSSH `authorized_keys` (`ssh-rsa`, `ssh-ed25519`, `ecdsa-sha2-nistp256`) parser with options, SHA-256/MD5 fingerprints, and `java.security.PublicKey` conversion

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

// 11. PEM/DER PKCS#1 <-> PKCS#8 Converter
String pkcs8Pem = CryptoPkiKit.pkcs1PrivatePemToPkcs8Pem(legacyPkcs1Pem);
PrivateKey privateKey = CryptoPkiKit.parsePemPrivateKey(legacyPkcs1Pem);

// 12. PKCS#10 X.509 CSR Builder & Self-Verifier
var csr = CryptoPkiKit.csrBuilder()
        .commonName("api.example.com")
        .organization("Acme Corp")
        .country("US")
        .addSanDns("*.api.example.com")
        .addSanIp("10.0.0.10")
        .build(ecKeyPair);
boolean csrValid = CryptoPkiKit.verifyCsrPem(csr.pem());

// 13. X.509 Certificate Chain Orderer & Verifier
var chainResult = CryptoPkiKit.verifyX509Chain(
        List.of(intermediateCert, leafCert), Set.of(rootCaCert), "v1.api.example.com");

// 14. X.509 SAN Extractor & RFC 6125 Wildcard Matcher
var sans = CryptoPkiKit.extractX509Sans(leafCert);
boolean hostOk = CryptoPkiKit.matchesX509Hostname(leafCert, "v1.api.example.com");

// 15. OpenSSH authorized_keys Parser & PublicKey Converter
var sshKey = CryptoPkiKit.parseSshAuthorizedKey(authorizedKeysLine).orElseThrow();
String sha256Fp = sshKey.sha256Fingerprint(); // "SHA256:..."
PublicKey jcaPubKey = CryptoPkiKit.sshKeyToPublicKey(sshKey);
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
.\gradlew.bat :modules:skill-crypto-pem-pkcs1-pkcs8-converter:jar
.\gradlew.bat :modules:skill-crypto-csr-pkcs10-builder:jar
.\gradlew.bat :modules:skill-crypto-x509-chain-verifier:jar
.\gradlew.bat :modules:skill-crypto-x509-san-extractor:jar
.\gradlew.bat :modules:skill-crypto-ssh-authorized-key-parser:jar
```
Built JAR artifacts are placed under `modules/<skill-name>/build/libs/<skill-name>-2.0.0.jar`.


---

## Batch 4 Extended Modules (16–20 — Total 20 Modules)
- `skill-crypto-ed25519-signature-lite` (`com.msp.crypto.ed25519`) — RFC 8032 Ed25519 keypair, Base64URL/DER serialization, sign/verify
- `skill-crypto-ecdsa-der-p1363-converter` (`com.msp.crypto.ecdsaconv`) — ASN.1 DER ↔ IEEE P1363 (`r||s`) ECDSA converter (P-256/P-384/P-521)
- `skill-crypto-hmac-request-signer` (`com.msp.crypto.hmacreq`) — Canonical HTTP request HMAC-SHA256 signer & skew-guarded verifier
- `skill-crypto-timing-safe-comparator` (`com.msp.crypto.timingsafe`) — Constant-time `byte[]`/`char[]`/UTF-8/Hex equality & memory wipe
- `skill-crypto-blake2b-digest-lite` (`com.msp.crypto.blake2b`) — RFC 7693 pure Java BLAKE2b variable-length hash & keyed MAC


---

## Batch 5 확장 모듈 (+5개 → 총 25모듈 통합)

| # | 모듈명 | 핵심 클래스 | 주요 기능 |
| :---: | --- | --- | --- |
| 21 | `skill-crypto-siphash24-prf-lite` | `SipHash24` | Hash-DoS 방어용 SipHash-2-4 64-bit 키드 해시/PRF |
| 22 | `skill-crypto-jwt-ecdsa-es256-signer` | `JwtEcdsaSigner` | ES256/ES384 ECDSA(P1363) JWT 서명 및 검증 |
| 23 | `skill-crypto-jwt-eddsa-ed25519-signer` | `JwtEdDsaSigner` | RFC 8037 EdDSA(Ed25519) JWT 서명 및 검증 |
| 24 | `skill-crypto-jwt-leeway-clock-validator` | `JwtLeewayClockValidator` | 클럭 스큐(Leeway)·`exp`/`nbf`/`iat`/Max-Age 정밀 검증 |
| 25 | `skill-crypto-jwt-audience-scope-matcher` | `JwtAudienceScopeMatcher` | JWT `aud` 및 계층적 와일드카드 `scope`/`scp` 권한 매처 |

```java
// SipHash-2-4, ES256/EdDSA JWT, Leeway & Scope Facade 사용 예시
long prf = CryptoPkiKit.sipHash24(key16, payload);
String jwt = CryptoPkiKit.signJwtEdDsa("{\"sub\":\"user-1\"}", edKeyPair.getPrivate());
var verified = CryptoPkiKit.verifyJwtEdDsa(jwt, edKeyPair.getPublic());
boolean allowed = CryptoPkiKit.jwtHasScope(List.of("orders:*"), "orders:read");
```


## Batch 6 추가 모듈 (총 30개 모듈)
- `skill-crypto-oauth2-pkce-s256-verifier`: RFC 7636 PKCE `S256` code_verifier/code_challenge 생성 및 상수시간 검증 (`CryptoPkiKit.generatePkceS256()`, `verifyPkceS256()`)
- `skill-crypto-oauth2-state-nonce-binder`: HMAC-SHA256 기반 OAuth2 CSRF `state` 및 OIDC `nonce` 무상태 바인딩 (`CryptoPkiKit.newOAuth2StateNonceBinder()`)
- `skill-crypto-oauth2-introspection-cache`: RFC 7662 토큰 인트로스펙션 응답 캐시 (`active`/`exp` TTL + 네거티브 캐싱, `CryptoPkiKit.newOAuth2IntrospectionCache()`)
- `skill-crypto-saml-assertion-xml-parser`: XXE 차단 SAML 2.0 Assertion 핵심 클레임/속성 파서 (`CryptoPkiKit.parseSamlAssertion()`)
- `skill-crypto-api-key-scoped-hash-store`: SHA-256 해시 기반 스코프 API 키 저장소 및 상수시간 검증 (`CryptoPkiKit.newScopedApiKeyHashStore()`)

## Batch 7 Expansion (Modules #31–#35)
- `skill-crypto-secret-zeroizer-guard`: `CryptoPkiKit.guardByteSecret(byte[])` — AutoCloseable `byte[]`/`char[]` 메모리 즉시 소거 가드
- `skill-crypto-key-version-ring-manager`: `CryptoPkiKit.newKeyVersionRingManager()` — 다중 버전 AES-GCM 키 링 로테이션·복호화·폐기 관리기
- `skill-crypto-format-preserving-feistel`: `CryptoPkiKit.newFormatPreservingFeistel(key)` — Feistel 네트워크 기반 포맷 보존 암호화(FPE-Lite)
- `skill-crypto-deterministic-siv-token`: `CryptoPkiKit.newDeterministicSivToken(masterKey)` — 검색 가능한 결정적 SIV 토큰화/역토큰화 엔진
- `skill-crypto-blind-index-hmac-builder`: `CryptoPkiKit.newBlindIndexHmacBuilder(key, bytes)` — 암호화 DB 컬럼 검색용 정규화 Blind Index HMAC 빌더


## Batch 8 Expansion (Modules #36–#40)
- `skill-crypto-password-breach-kanonymity`: `CryptoPkiKit.checkPasswordBreachRange(...)` — SHA-1 5바이트 k-Anonymity 유출 비밀번호 프리픽스 매처
- `skill-crypto-password-policy-validator`: `CryptoPkiKit.newNistPasswordPolicyValidator()` — NIST SP 800-63B 비밀번호 정책·사전어·반복문자 검증기
- `skill-crypto-otp-backup-recovery-codes`: `CryptoPkiKit.generateBackupRecoveryCodes(...)` — 일회용 2FA 복구 코드 생성·솔트 SHA-256 해싱·소진 관리기
- `skill-crypto-mtls-client-dn-extractor`: `CryptoPkiKit.parseMtlsClientDn(...)` — mTLS 클라이언트 인증서 RFC 2253 DN/CN/OU/O/C 파서
- `skill-crypto-jwk-thumbprint-uri-builder`: `CryptoPkiKit.buildJwkThumbprintUri(...)` — RFC 9278 JWK Thumbprint URI 생성·파싱기

## Batch 9 Expansion (Modules #41–#45)
- `skill-crypto-jws-json-serialization-codec`: `CryptoPkiKit.signFlattenedJwsJsonHs256(...)` — RFC 7515 JWS General/Flattened JSON 직렬화 코덱
- `skill-crypto-paseto-v4-public-verifier`: `CryptoPkiKit.signPasetoV4Public(...)` — PASETO v4.public Ed25519 토큰 생성·검증기
- `skill-crypto-signed-cookie-tamper-guard`: `CryptoPkiKit.newSignedCookieGuard(...)` — HMAC-SHA256 서명 쿠키 위변조 방지 래퍼
- `skill-crypto-signed-url-expiry-generator`: `CryptoPkiKit.newSignedUrlGenerator(...)` — 만료시간·IP 제한 포함 Presigned URL 생성/검증기
- `skill-crypto-csrf-double-submit-token`: `CryptoPkiKit.newCsrfDoubleSubmitGuard(...)` — Double-Submit Cookie CSRF 토큰 발급·검증기

## Batch 10 Expansion (Modules #46–#50 — 50 Modules Complete)
- `skill-crypto-pgp-armor-block-parser`: `CryptoPkiKit.parsePgpArmor(text)` — RFC 4880 ASCII Armor(PGP/PEM) 헤더·CRC-24 체크섬 파서
- `skill-crypto-asn1-oid-registry-resolver`: `CryptoPkiKit.resolveAsn1OidName(oid)` — ASN.1 OID ↔ 알고리즘/커브/X.509 속성 양방향 해석기
- `skill-crypto-keystore-jks-pkcs12-inspector`: `CryptoPkiKit.inspectKeystore(...)` — JKS/PKCS12 키스토어 별칭·만료일·임박 인증서 감사기
- `skill-crypto-tls-cipher-suite-auditor`: `CryptoPkiKit.auditTlsCipherSuite(proto, suite)` — TLS 프로토콜·암호 스위트 보안 등급(A/B/C/F) 평가기
- `skill-crypto-secure-random-pool-drbg`: `CryptoPkiKit.newReseedingRandomPool(...)` — 호출/바이트 기반 재시딩 정책 포함 SecureRandom DRBG 래퍼
