package com.msp.val.crlfguard;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class HeaderCrlfInjectionGuardTest {

    @Test
    void acceptsCleanHeaderValues() {
        String value = "application/json; charset=UTF-8";
        assertTrue(HeaderCrlfInjectionGuard.isSafe(value));
        assertEquals(value, HeaderCrlfInjectionGuard.requireSafe("Content-Type", value));
        assertTrue(HeaderCrlfInjectionGuard.inspect(value).findings().isEmpty());
    }

    @Test
    void detectsAndBlocksRawCrLfInjection() {
        String malicious = "en-US\r\nSet-Cookie: session=hijacked";
        CrlfInspectionResult result = HeaderCrlfInjectionGuard.inspect(malicious);
        assertFalse(result.safe());
        assertEquals(2, result.findings().size());
        assertEquals("RAW_CR", result.findings().get(0).type());
        assertEquals("RAW_LF", result.findings().get(1).type());

        CrlfInjectionException ex = assertThrows(
                CrlfInjectionException.class,
                () -> HeaderCrlfInjectionGuard.requireSafe("Accept-Language", malicious));
        assertEquals(2, ex.findings().size());
    }

    @Test
    void detectsAndSanitizesUrlEncodedCrLfCaseInsensitively() {
        String malicious = "https://example.com/ok%0d%0ASet-Cookie:%20admin=true";
        CrlfInspectionResult result = HeaderCrlfInjectionGuard.inspect(malicious);
        assertFalse(result.safe());
        assertEquals(2, result.findings().size());
        assertEquals("ENCODED_CR", result.findings().get(0).type());
        assertEquals("ENCODED_LF", result.findings().get(1).type());

        String sanitized = HeaderCrlfInjectionGuard.sanitize(malicious);
        assertTrue(HeaderCrlfInjectionGuard.isSafe(sanitized));
        assertEquals("https://example.com/okSet-Cookie:%20admin=true", sanitized);
    }

    @Test
    void detectsAndSanitizesUnicodeLineAndParagraphSeparators() {
        String malicious = "val1\u2028X-Injected: yes\u2029tail";
        CrlfInspectionResult result = HeaderCrlfInjectionGuard.inspect(malicious);
        assertFalse(result.safe());
        assertEquals(2, result.findings().size());
        assertEquals("UNICODE_LINE_SEPARATOR", result.findings().get(0).type());
        assertEquals("UNICODE_PARAGRAPH_SEPARATOR", result.findings().get(1).type());

        String sanitized = HeaderCrlfInjectionGuard.sanitize(malicious, " ");
        assertTrue(HeaderCrlfInjectionGuard.isSafe(sanitized));
        assertEquals("val1 X-Injected: yes tail", sanitized);
    }

    @Test
    void fixedPointSanitizationDefeatsNestedBypass() {
        // Removing inner "%0d" from "%0%0da" yields "%0a", which must also be stripped
        String crafted = "hello%0%0daworld";
        String sanitized = HeaderCrlfInjectionGuard.sanitize(crafted);
        assertTrue(HeaderCrlfInjectionGuard.isSafe(sanitized));
        assertEquals("helloworld", sanitized);
    }

    @Test
    void validatesHeaderNamesAndHeaderMapsStrictly() {
        assertThrows(CrlfInjectionException.class,
                () -> HeaderCrlfInjectionGuard.requireSafe("X-Bad:Name", "ok"));
        assertThrows(CrlfInjectionException.class,
                () -> HeaderCrlfInjectionGuard.requireSafe("X-Bad\r\nName", "ok"));

        Map<String, String> valid = HeaderCrlfInjectionGuard.validateHeaders(Map.of(
                "X-Request-Id", "req-123",
                "Cache-Control", "no-store"));
        assertEquals("req-123", valid.get("X-Request-Id"));

        assertThrows(CrlfInjectionException.class, () -> HeaderCrlfInjectionGuard.validateHeaders(Map.of(
                "X-Good", "ok",
                "Location", "/home%0aSet-Cookie:a=b")));
    }

    @Test
    void rejectsNullInputsAndUnsafeReplacement() {
        assertThrows(IllegalArgumentException.class, () -> HeaderCrlfInjectionGuard.inspect(null));
        assertThrows(IllegalArgumentException.class, () -> HeaderCrlfInjectionGuard.sanitize(null));
        assertThrows(IllegalArgumentException.class, () -> HeaderCrlfInjectionGuard.sanitize("abc", "\n"));
        assertThrows(IllegalArgumentException.class, () -> HeaderCrlfInjectionGuard.requireSafe(" ", "val"));
        assertThrows(IllegalArgumentException.class, () -> HeaderCrlfInjectionGuard.validateHeaders(null));
    }
}
