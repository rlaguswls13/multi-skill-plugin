package com.msp.http.reqfp;

import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class HttpRequestFingerprinterTest {

    @Test
    void producesIdenticalHashRegardlessOfQueryAndHeaderOrder() {
        String h1 = HttpRequestFingerprinter.fingerprintSha256(
                "get", "/api/items/", Map.of("b", "2", "a", "1"),
                Map.of("Accept", "application/json", "X-Ignored", "111"), Set.of("accept"));
        String h2 = HttpRequestFingerprinter.fingerprintSha256(
                "GET", "/api/items", Map.of("a", "1", "b", "2"),
                Map.of("accept", "application/json", "X-Ignored", "999"), Set.of("Accept"));
        assertEquals(h1, h2);
        assertEquals(64, h1.length());
    }

    @Test
    void producesDifferentHashWhenMethodOrIncludedHeaderDiffers() {
        String getHash = HttpRequestFingerprinter.fingerprintSha256(
                "GET", "/orders", Map.of(), Map.of("Authorization", "tok1"), Set.of("authorization"));
        String postHash = HttpRequestFingerprinter.fingerprintSha256(
                "POST", "/orders", Map.of(), Map.of("Authorization", "tok1"), Set.of("authorization"));
        String otherAuth = HttpRequestFingerprinter.fingerprintSha256(
                "GET", "/orders", Map.of(), Map.of("Authorization", "tok2"), Set.of("authorization"));
        assertNotEquals(getHash, postHash);
        assertNotEquals(getHash, otherAuth);
    }

    @Test
    void canonicalizesTrailingSlashWhilePreservingRoot() {
        String root = HttpRequestFingerprinter.canonicalize("GET", "/", Map.of(), Map.of(), Set.of());
        assertTrue(root.startsWith("GET\n/\n"));
    }
}
