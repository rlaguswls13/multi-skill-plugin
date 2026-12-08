package com.msp.starter.security;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import javax.crypto.SecretKey;
import java.time.Duration;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class SecurityAuthKitTest {

    private static final String TEST_SECRET = "01234567890123456789012345678901";

    @Test
    @DisplayName("Integrated security kit facade test")
    void testSecurityAuthKit() {
        // Password
        String hash = SecurityAuthKit.hashPassword("mySecret123");
        assertTrue(SecurityAuthKit.verifyPassword("mySecret123", hash));
        assertFalse(SecurityAuthKit.verifyPassword("wrongPass", hash));

        // AES
        SecretKey key = SecurityAuthKit.generateAesKey();
        String cipher = SecurityAuthKit.encryptAes("sensitiveData", key);
        assertEquals("sensitiveData", SecurityAuthKit.decryptAes(cipher, key));

        // JWT
        String token = SecurityAuthKit.createJwt("user1", Map.of("role", "admin"), Duration.ofMinutes(10), TEST_SECRET);
        assertTrue(SecurityAuthKit.verifyJwt(token, TEST_SECRET));
        assertFalse(SecurityAuthKit.verifyJwt(token, "wrongsecretwrongsecretwrongsecret1"));

        // Sanitizer
        assertEquals("&lt;script&gt;alert(1)&lt;/script&gt;", SecurityAuthKit.escapeHtml("<script>alert(1)</script>"));
        assertTrue(SecurityAuthKit.maskPii("010-1234-5678").contains("****"));
    }

    @Test
    @DisplayName("Generate salted unique password hashes and reject mismatched passwords")
    void testPasswordHashingSaltedAndVerification() {
        String raw = "P@ssw0rd!2026";
        String hash1 = SecurityAuthKit.hashPassword(raw);
        String hash2 = SecurityAuthKit.hashPassword(raw);

        assertNotEquals(hash1, hash2);
        assertTrue(SecurityAuthKit.verifyPassword(raw, hash1));
        assertTrue(SecurityAuthKit.verifyPassword(raw, hash2));
        assertFalse(SecurityAuthKit.verifyPassword("P@ssw0rd!2025", hash1));
    }

    @Test
    @DisplayName("Produce unique AES-GCM ciphertexts, support Unicode, and fail on wrong key")
    void testAesEncryptionUniquenessUnicodeAndWrongKey() {
        SecretKey key1 = SecurityAuthKit.generateAesKey();
        SecretKey key2 = SecurityAuthKit.generateAesKey();

        String plain = "보안 테스트 payload 🚀";
        String c1 = SecurityAuthKit.encryptAes(plain, key1);
        String c2 = SecurityAuthKit.encryptAes(plain, key1);

        assertNotEquals(c1, c2);
        assertEquals(plain, SecurityAuthKit.decryptAes(c1, key1));
        assertEquals(plain, SecurityAuthKit.decryptAes(c2, key1));
        assertThrows(Exception.class, () -> SecurityAuthKit.decryptAes(c1, key2));
    }

    @Test
    @DisplayName("Verify JWT with null claims/ttl and reject expired, tampered, or malformed tokens")
    void testJwtEdgeCasesAndTamperRejection() {
        String noClaimsToken = SecurityAuthKit.createJwt("anon", null, null, TEST_SECRET);
        assertTrue(SecurityAuthKit.verifyJwt(noClaimsToken, TEST_SECRET));

        String expiredToken = SecurityAuthKit.createJwt("expired-user", Map.of(), Duration.ofSeconds(-60), TEST_SECRET);
        assertFalse(SecurityAuthKit.verifyJwt(expiredToken, TEST_SECRET));

        String tampered = noClaimsToken + "tampered";
        assertFalse(SecurityAuthKit.verifyJwt(tampered, TEST_SECRET));
        assertFalse(SecurityAuthKit.verifyJwt("not.a.jwt", TEST_SECRET));
        assertFalse(SecurityAuthKit.verifyJwt("", TEST_SECRET));
    }

    @Test
    @DisplayName("Escape dangerous HTML characters while preserving safe plain text")
    void testHtmlEscapingEdgeCases() {
        String dirty = "<div class=\"x\" data-a='y'>A & B</div>";
        String escaped = SecurityAuthKit.escapeHtml(dirty);

        assertFalse(escaped.contains("<div"));
        assertTrue(escaped.contains("&lt;div"));
        assertTrue(escaped.contains("&amp;"));
        assertTrue(escaped.contains("&quot;"));

        assertEquals("Safe plain text 123", SecurityAuthKit.escapeHtml("Safe plain text 123"));
    }

    @Test
    @DisplayName("Mask phone and email PII while leaving non-sensitive text readable")
    void testPiiMaskingPhoneEmailAndSafeText() {
        String input = "연락처: 010-9876-5432, 이메일: alice.kim@example.com";
        String masked = SecurityAuthKit.maskPii(input);

        assertFalse(masked.contains("9876"));
        assertFalse(masked.contains("alice.kim@example.com"));
        assertTrue(masked.contains("연락처:"));

        String clean = "No personal data here.";
        assertEquals(clean, SecurityAuthKit.maskPii(clean));
    }
}
