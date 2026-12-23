package com.msp.msg.envhmac;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Objects;

/**
 * Pure Java 21 message envelope HMAC-SHA256 integrity signer and constant-time tamper verifier.
 */
public final class MessageEnvelopeHmacIntegrity {

    public record SignedEnvelope(String id, String type, long timestampEpochMs, String payload, String signatureHex) {
    }

    private final byte[] secretKey;

    public MessageEnvelopeHmacIntegrity(byte[] secretKey) {
        if (secretKey == null || secretKey.length == 0) {
            throw new IllegalArgumentException("secretKey must not be empty");
        }
        this.secretKey = secretKey.clone();
    }

    public SignedEnvelope sign(String id, String type, long timestampEpochMs, String payload) {
        Objects.requireNonNull(id, "id must not be null");
        Objects.requireNonNull(type, "type must not be null");
        Objects.requireNonNull(payload, "payload must not be null");
        String sig = computeHmacHex(canonical(id, type, timestampEpochMs, payload));
        return new SignedEnvelope(id, type, timestampEpochMs, payload, sig);
    }

    public boolean verify(SignedEnvelope envelope) {
        Objects.requireNonNull(envelope, "envelope must not be null");
        if (envelope.signatureHex() == null) {
            return false;
        }
        String expected = computeHmacHex(canonical(
                envelope.id(), envelope.type(), envelope.timestampEpochMs(), envelope.payload()));
        return MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8),
                envelope.signatureHex().getBytes(StandardCharsets.UTF_8));
    }

    private static String canonical(String id, String type, long ts, String payload) {
        return id.length() + ":" + id + "|" + type.length() + ":" + type + "|" + ts + "|" + payload;
    }

    private String computeHmacHex(String data) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secretKey, "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(data.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HMAC-SHA256 computation failed", e);
        }
    }
}
