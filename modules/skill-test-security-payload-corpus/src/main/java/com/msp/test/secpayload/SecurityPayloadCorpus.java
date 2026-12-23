package com.msp.test.secpayload;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Predicate;

/**
 * Pure Java 21 security regression payload corpus (SQLi, XSS, Path Traversal, SSRF, CRLF) for defense verification.
 */
public final class SecurityPayloadCorpus {

    public enum Category { SQLI, XSS, PATH_TRAVERSAL, SSRF, CRLF }

    public record DefenseReport(Category category, int totalPayloads, List<String> bypassedPayloads) {
        public boolean allBlocked() {
            return bypassedPayloads.isEmpty();
        }
    }

    private static final Map<Category, List<String>> CORPUS = Map.of(
            Category.SQLI, List.of("' OR '1'='1", "1; DROP TABLE users--", "admin'/*", "' UNION SELECT NULL--"),
            Category.XSS, List.of("<script>alert(1)</script>", "<img src=x onerror=alert(1)>", "javascript:alert(1)"),
            Category.PATH_TRAVERSAL, List.of("../../../etc/passwd", "..\\..\\windows\\win.ini", "%2e%2e%2fsecret"),
            Category.SSRF, List.of("http://169.254.169.254/latest/meta-data/", "http://127.0.0.1:8080/admin", "http://[::1]/"),
            Category.CRLF, List.of("val\r\nSet-Cookie: evil=1", "user\nX-Injected: true")
    );

    private SecurityPayloadCorpus() {
    }

    public static List<String> payloads(Category category) {
        Objects.requireNonNull(category, "category must not be null");
        return CORPUS.get(category);
    }

    public static DefenseReport verifyAllBlocked(Category category, Predicate<String> isBlocked) {
        Objects.requireNonNull(isBlocked, "isBlocked must not be null");
        List<String> list = payloads(category);
        List<String> bypassed = list.stream().filter(p -> !isBlocked.test(p)).toList();
        return new DefenseReport(category, list.size(), bypassed);
    }
}
