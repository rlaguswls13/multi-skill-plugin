package com.msp.http.wshandshake;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class WebSocketHandshakeKeyTest {

    @Test
    void matchesRfc6455OfficialExample() {
        String clientKey = "dGhlIHNhbXBsZSBub25jZQ==";
        String expectedAccept = "s3pPLMBiTxaQ9kYGzzhZRbK+xOo=";
        assertEquals(expectedAccept, WebSocketHandshakeKey.computeAcceptHeader(clientKey));
        assertTrue(WebSocketHandshakeKey.verifyAcceptHeader(clientKey, expectedAccept));
    }

    @Test
    void generatesValid16ByteBase64ClientKey() {
        String key = WebSocketHandshakeKey.generateClientKey();
        assertTrue(WebSocketHandshakeKey.isValidClientKey(key));
        String accept = WebSocketHandshakeKey.computeAcceptHeader(key);
        assertTrue(WebSocketHandshakeKey.verifyAcceptHeader(key, accept));
    }

    @Test
    void rejectsMalformedKeysAndMismatchedAccept() {
        assertFalse(WebSocketHandshakeKey.isValidClientKey("not-16-bytes"));
        assertThrows(IllegalArgumentException.class, () -> WebSocketHandshakeKey.computeAcceptHeader("abc"));
        assertFalse(WebSocketHandshakeKey.verifyAcceptHeader("dGhlIHNhbXBsZSBub25jZQ==", "wrong=="));
    }
}
