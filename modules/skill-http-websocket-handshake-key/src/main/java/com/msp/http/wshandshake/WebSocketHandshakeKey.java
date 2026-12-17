package com.msp.http.wshandshake;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * Pure Java RFC 6455 WebSocket Opening Handshake key generator and validator.
 * Computes {@code Sec-WebSocket-Accept = Base64(SHA-1(Sec-WebSocket-Key + "258EAFA5-E914-47DA-95CA-C5AB0DC85B11"))}.
 */
public final class WebSocketHandshakeKey {

    public static final String RFC6455_GUID = "258EAFA5-E914-47DA-95CA-C5AB0DC85B11";
    private static final SecureRandom RANDOM = new SecureRandom();

    private WebSocketHandshakeKey() {
    }

    public static String generateClientKey() {
        byte[] nonce = new byte[16];
        RANDOM.nextBytes(nonce);
        return Base64.getEncoder().encodeToString(nonce);
    }

    public static boolean isValidClientKey(String clientKey) {
        if (clientKey == null || clientKey.isBlank()) {
            return false;
        }
        try {
            byte[] decoded = Base64.getDecoder().decode(clientKey.trim());
            return decoded.length == 16;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    public static String computeAcceptHeader(String clientKey) {
        if (!isValidClientKey(clientKey)) {
            throw new IllegalArgumentException("Invalid RFC 6455 Sec-WebSocket-Key (must be Base64 of 16 bytes)");
        }
        try {
            MessageDigest sha1 = MessageDigest.getInstance("SHA-1");
            byte[] digest = sha1.digest((clientKey.trim() + RFC6455_GUID).getBytes(StandardCharsets.US_ASCII));
            return Base64.getEncoder().encodeToString(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-1 unavailable", e);
        }
    }

    public static boolean verifyAcceptHeader(String clientKey, String acceptHeader) {
        if (!isValidClientKey(clientKey) || acceptHeader == null || acceptHeader.isBlank()) {
            return false;
        }
        String expected = computeAcceptHeader(clientKey);
        return MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.US_ASCII),
                acceptHeader.trim().getBytes(StandardCharsets.US_ASCII));
    }
}
