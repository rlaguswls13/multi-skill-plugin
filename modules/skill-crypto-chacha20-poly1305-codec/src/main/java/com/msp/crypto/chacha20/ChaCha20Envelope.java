package com.msp.crypto.chacha20;

import java.util.Arrays;
import java.util.Base64;

/**
 * Immutable ChaCha20-Poly1305 AEAD envelope containing the 96-bit nonce and
 * ciphertext with appended 128-bit Poly1305 authentication tag.
 */
public record ChaCha20Envelope(byte[] nonce, byte[] ciphertextWithTag) {

    public static final int NONCE_SIZE_BYTES = 12;
    public static final int TAG_SIZE_BYTES = 16;

    public ChaCha20Envelope {
        if (nonce == null || nonce.length != NONCE_SIZE_BYTES) {
            throw new IllegalArgumentException("nonce must be exactly " + NONCE_SIZE_BYTES + " bytes");
        }
        if (ciphertextWithTag == null || ciphertextWithTag.length < TAG_SIZE_BYTES) {
            throw new IllegalArgumentException(
                    "ciphertextWithTag must be at least " + TAG_SIZE_BYTES + " bytes");
        }
        nonce = Arrays.copyOf(nonce, nonce.length);
        ciphertextWithTag = Arrays.copyOf(ciphertextWithTag, ciphertextWithTag.length);
    }

    @Override
    public byte[] nonce() {
        return Arrays.copyOf(nonce, nonce.length);
    }

    @Override
    public byte[] ciphertextWithTag() {
        return Arrays.copyOf(ciphertextWithTag, ciphertextWithTag.length);
    }

    public byte[] toBytes() {
        byte[] out = new byte[nonce.length + ciphertextWithTag.length];
        System.arraycopy(nonce, 0, out, 0, nonce.length);
        System.arraycopy(ciphertextWithTag, 0, out, nonce.length, ciphertextWithTag.length);
        return out;
    }

    public static ChaCha20Envelope fromBytes(byte[] combined) {
        if (combined == null || combined.length < NONCE_SIZE_BYTES + TAG_SIZE_BYTES) {
            throw new IllegalArgumentException(
                    "Encoded ChaCha20 envelope must be at least " + (NONCE_SIZE_BYTES + TAG_SIZE_BYTES) + " bytes");
        }
        byte[] nonce = Arrays.copyOfRange(combined, 0, NONCE_SIZE_BYTES);
        byte[] ct = Arrays.copyOfRange(combined, NONCE_SIZE_BYTES, combined.length);
        return new ChaCha20Envelope(nonce, ct);
    }

    public String toBase64() {
        return Base64.getEncoder().encodeToString(toBytes());
    }

    public static ChaCha20Envelope fromBase64(String base64) {
        if (base64 == null || base64.isBlank()) {
            throw new IllegalArgumentException("base64 envelope must not be null or blank");
        }
        return fromBytes(Base64.getDecoder().decode(base64));
    }
}
