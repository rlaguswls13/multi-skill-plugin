package com.msp.crypto.hmacreq;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class HmacRequestSignerTest {

    @Test
    void signsAndVerifiesValidRequest() {
        HmacRequestSigner signer = new HmacRequestSigner("super-secret-key");
        Instant ts = Instant.parse("2026-12-15T00:00:00Z");
        var req = new HmacRequestSigner.RequestSpec("POST", "/v1/orders",
                Map.of("b", "2", "a", "1"), "{\"qty\":5}".getBytes(StandardCharsets.UTF_8), ts);

        String sig = signer.sign(req);
        assertEquals(64, sig.length());
        assertTrue(signer.verify(req, sig, ts.plusSeconds(30), Duration.ofMinutes(5)));
    }

    @Test
    void canonicalizesQueryParameterOrder() {
        HmacRequestSigner signer = new HmacRequestSigner("k1");
        Instant ts = Instant.parse("2026-12-15T00:00:00Z");

        Map<String, String> q1 = new LinkedHashMap<>();
        q1.put("z", "9");
        q1.put("a", "1");
        Map<String, String> q2 = new LinkedHashMap<>();
        q2.put("a", "1");
        q2.put("z", "9");

        var r1 = new HmacRequestSigner.RequestSpec("get", "/items", q1, null, ts);
        var r2 = new HmacRequestSigner.RequestSpec("GET", "/items", q2, new byte[0], ts);
        assertEquals(signer.sign(r1), signer.sign(r2));
    }

    @Test
    void rejectsExpiredTimestampOutsideMaxSkew() {
        HmacRequestSigner signer = new HmacRequestSigner("k1");
        Instant ts = Instant.parse("2026-12-15T00:00:00Z");
        var req = new HmacRequestSigner.RequestSpec("GET", "/ping", Map.of(), null, ts);
        String sig = signer.sign(req);

        assertFalse(signer.verify(req, sig, ts.plusSeconds(301), Duration.ofMinutes(5)));
    }

    @Test
    void rejectsTamperedBodyOrWrongKey() {
        HmacRequestSigner s1 = new HmacRequestSigner("key-1");
        HmacRequestSigner s2 = new HmacRequestSigner("key-2");
        Instant ts = Instant.parse("2026-12-15T00:00:00Z");

        var r1 = new HmacRequestSigner.RequestSpec("POST", "/pay", Map.of(), "100".getBytes(StandardCharsets.UTF_8), ts);
        var r2 = new HmacRequestSigner.RequestSpec("POST", "/pay", Map.of(), "999".getBytes(StandardCharsets.UTF_8), ts);

        String sig = s1.sign(r1);
        assertFalse(s1.verify(r2, sig, ts, Duration.ofMinutes(1)));
        assertFalse(s2.verify(r1, sig, ts, Duration.ofMinutes(1)));
    }

    @Test
    void rejectsEmptySecretKeyAndBlankSignature() {
        assertThrows(IllegalArgumentException.class, () -> new HmacRequestSigner(new byte[0]));
        HmacRequestSigner signer = new HmacRequestSigner("ok");
        Instant ts = Instant.parse("2026-12-15T00:00:00Z");
        var req = new HmacRequestSigner.RequestSpec("GET", "/", Map.of(), null, ts);
        assertFalse(signer.verify(req, "", ts, Duration.ofMinutes(1)));
        assertFalse(signer.verify(req, null, ts, Duration.ofMinutes(1)));
    }
}
