package com.msp.crypto.aesgcmsiv;

import java.util.Arrays;
import java.util.Base64;

/**
 * Immutable sealed output of {@link AesGcmSivLite}, containing the 96-bit synthetic IV
 * and the AES-GCM ciphertext with appended 128-bit authentication tag.
 */
public record AesGcmSivCiphertext(byte[] syntheticIv, byte[] ciphertextWithTag) {

    public static final int SYNTHETIC_IV_BYTES = 12;
    public static final int GCM_TAG_BYTES = 16;

    public AesGcmSivCiphertext {
        if (syntheticIv == null || syntheticIv.length != SYNTHETIC_IV_BYTES) {
            throw new IllegalArgumentException("syntheticIv must be exactly " + SYNTHETIC_IV_BYTES + " bytes");
        }
        if (ciphertextWithTag == null || ciphertextWithTag.length < GCM_TAG_BYTES) {
            throw new IllegalArgumentException(
                    "ciphertextWithTag must be at least " + GCM_TAG_BYTES + " bytes");
        }
        syntheticIv = Arrays.copyOf(syntheticIv, syntheticIv.length);
        ciphertextWithTag = Arrays.copyOf(ciphertextWithTag, ciphertextWithTag.length);
    }

    @Override
    public byte[] syntheticIv() {
        return Arrays.copyOf(syntheticIv, syntheticIv.length);
    }

    @Override
    public byte[] ciphertextWithTag() {
        return Arrays.copyOf(ciphertextWithTag, ciphertextWithTag.length);
    }

    public byte[] toBytes() {
        byte[] out = new byte[syntheticIv.length + ciphertextWithTag.length];
        System.arraycopy(syntheticIv, 0, out, 0, syntheticIv.length);
        System.arraycopy(ciphertextWithTag, 0, out, syntheticIv.length, ciphertextWithTag.length);
        return out;
    }

    public static AesGcmSivCiphertext fromBytes(byte[] combined) {
        if (combined == null || combined.length < SYNTHETIC_IV_BYTES + GCM_TAG_BYTES) {
            throw new IllegalArgumentException(
                    "Encoded ciphertext must be at least " + (SYNTHETIC_IV_BYTES + GCM_TAG_BYTES) + " bytes");
        }
        byte[] siv = Arrays.copyOfRange(combined, 0, SYNTHETIC_IV_BYTES);
        byte[] ct = Arrays.copyOfRange(combined, SYNTHETIC_IV_BYTES, combined.length);
        return new AesGcmSivCiphertext(siv, ct);
    }

    public String toBase64() {
        return Base64.getEncoder().encodeToString(toBytes());
    }

    public static AesGcmSivCiphertext fromBase64(String base64) {
        if (base64 == null || base64.isBlank()) {
            throw new IllegalArgumentException("base64 ciphertext must not be null or blank");
        }
        return fromBytes(Base64.getDecoder().decode(base64));
    }
}
