package com.msp.crypto.envelope;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Base64;

/**
 * Immutable self-describing envelope containing the KEK key ID, wrapped DEK, payload AES-GCM IV,
 * and AES-GCM ciphertext with authentication tag.
 */
public record EncryptedEnvelope(String keyId, byte[] wrappedDek, byte[] iv, byte[] ciphertextWithTag) {

    private static final byte FORMAT_VERSION = 1;
    public static final int IV_SIZE_BYTES = 12;
    public static final int GCM_TAG_BYTES = 16;

    public EncryptedEnvelope {
        if (keyId == null || keyId.isBlank()) {
            throw new IllegalArgumentException("keyId must not be null or blank");
        }
        if (wrappedDek == null || wrappedDek.length == 0) {
            throw new IllegalArgumentException("wrappedDek must not be null or empty");
        }
        if (iv == null || iv.length != IV_SIZE_BYTES) {
            throw new IllegalArgumentException("iv must be exactly " + IV_SIZE_BYTES + " bytes");
        }
        if (ciphertextWithTag == null || ciphertextWithTag.length < GCM_TAG_BYTES) {
            throw new IllegalArgumentException("ciphertextWithTag must be at least " + GCM_TAG_BYTES + " bytes");
        }
        wrappedDek = Arrays.copyOf(wrappedDek, wrappedDek.length);
        iv = Arrays.copyOf(iv, iv.length);
        ciphertextWithTag = Arrays.copyOf(ciphertextWithTag, ciphertextWithTag.length);
    }

    @Override
    public byte[] wrappedDek() {
        return Arrays.copyOf(wrappedDek, wrappedDek.length);
    }

    @Override
    public byte[] iv() {
        return Arrays.copyOf(iv, iv.length);
    }

    @Override
    public byte[] ciphertextWithTag() {
        return Arrays.copyOf(ciphertextWithTag, ciphertextWithTag.length);
    }

    public byte[] toBytes() {
        byte[] keyIdBytes = keyId.getBytes(StandardCharsets.UTF_8);
        if (keyIdBytes.length > 0xFFFF || wrappedDek.length > 0xFFFF) {
            throw new IllegalStateException("keyId or wrappedDek exceeds 65535 bytes");
        }
        int totalLen = 1 + 2 + keyIdBytes.length + 2 + wrappedDek.length + 1 + iv.length + ciphertextWithTag.length;
        ByteBuffer buf = ByteBuffer.allocate(totalLen);
        buf.put(FORMAT_VERSION);
        buf.putShort((short) keyIdBytes.length);
        buf.put(keyIdBytes);
        buf.putShort((short) wrappedDek.length);
        buf.put(wrappedDek);
        buf.put((byte) iv.length);
        buf.put(iv);
        buf.put(ciphertextWithTag);
        return buf.array();
    }

    public static EncryptedEnvelope fromBytes(byte[] encoded) {
        if (encoded == null || encoded.length < 1 + 2 + 1 + 2 + 1 + 1 + IV_SIZE_BYTES + GCM_TAG_BYTES) {
            throw new IllegalArgumentException("Encoded envelope is null or too short");
        }
        ByteBuffer buf = ByteBuffer.wrap(encoded);
        byte version = buf.get();
        if (version != FORMAT_VERSION) {
            throw new IllegalArgumentException("Unsupported envelope format version: " + version);
        }
        int keyIdLen = Short.toUnsignedInt(buf.getShort());
        if (keyIdLen == 0 || buf.remaining() < keyIdLen + 2) {
            throw new IllegalArgumentException("Malformed envelope keyId length");
        }
        byte[] keyIdBytes = new byte[keyIdLen];
        buf.get(keyIdBytes);
        String keyId = new String(keyIdBytes, StandardCharsets.UTF_8);

        int wrappedLen = Short.toUnsignedInt(buf.getShort());
        if (wrappedLen == 0 || buf.remaining() < wrappedLen + 1) {
            throw new IllegalArgumentException("Malformed envelope wrappedDek length");
        }
        byte[] wrappedDek = new byte[wrappedLen];
        buf.get(wrappedDek);

        int ivLen = Byte.toUnsignedInt(buf.get());
        if (ivLen != IV_SIZE_BYTES || buf.remaining() < ivLen + GCM_TAG_BYTES) {
            throw new IllegalArgumentException("Malformed envelope IV or ciphertext length");
        }
        byte[] iv = new byte[ivLen];
        buf.get(iv);

        byte[] ciphertextWithTag = new byte[buf.remaining()];
        buf.get(ciphertextWithTag);
        return new EncryptedEnvelope(keyId, wrappedDek, iv, ciphertextWithTag);
    }

    public String toBase64() {
        return Base64.getEncoder().encodeToString(toBytes());
    }

    public static EncryptedEnvelope fromBase64(String base64) {
        if (base64 == null || base64.isBlank()) {
            throw new IllegalArgumentException("base64 envelope must not be null or blank");
        }
        return fromBytes(Base64.getDecoder().decode(base64));
    }
}
