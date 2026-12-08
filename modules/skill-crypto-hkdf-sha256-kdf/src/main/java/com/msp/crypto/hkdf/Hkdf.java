package com.msp.crypto.hkdf;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.security.GeneralSecurityException;
import java.util.HexFormat;
import java.util.Objects;

/**
 * Pure Java 21 implementation of RFC 5869 HMAC-based Extract-and-Expand Key Derivation Function (HKDF).
 * Supports HKDF-SHA256 and HKDF-SHA512 with zero external dependencies.
 */
public final class Hkdf {

    private static final Hkdf SHA256_INSTANCE = new Hkdf(HkdfAlgorithm.HMAC_SHA256);
    private static final Hkdf SHA512_INSTANCE = new Hkdf(HkdfAlgorithm.HMAC_SHA512);
    private static final byte[] EMPTY_BYTES = new byte[0];

    private final HkdfAlgorithm algorithm;

    private Hkdf(HkdfAlgorithm algorithm) {
        this.algorithm = Objects.requireNonNull(algorithm, "algorithm must not be null");
    }

    public static Hkdf sha256() {
        return SHA256_INSTANCE;
    }

    public static Hkdf sha512() {
        return SHA512_INSTANCE;
    }

    public static Hkdf of(HkdfAlgorithm algorithm) {
        Objects.requireNonNull(algorithm, "algorithm must not be null");
        return switch (algorithm) {
            case HMAC_SHA256 -> SHA256_INSTANCE;
            case HMAC_SHA512 -> SHA512_INSTANCE;
        };
    }

    public HkdfAlgorithm algorithm() {
        return algorithm;
    }

    /**
     * RFC 5869 Section 2.2: HKDF-Extract(salt, IKM) -> PRK.
     *
     * @param salt optional salt value (if null or empty, a zero-filled byte array of HashLen is used)
     * @param ikm  input keying material (must not be null)
     * @return pseudorandom key (PRK) of length {@code HashLen}
     */
    public byte[] extract(byte[] salt, byte[] ikm) {
        Objects.requireNonNull(ikm, "ikm must not be null");
        byte[] effectiveSalt = (salt == null || salt.length == 0)
                ? new byte[algorithm.hashLengthBytes()]
                : salt;
        return hmac(effectiveSalt, ikm);
    }

    /**
     * RFC 5869 Section 2.3: HKDF-Expand(PRK, info, L) -> OKM.
     *
     * @param prk    pseudorandom key (must not be null or empty)
     * @param info   optional context and application specific information (null treated as empty)
     * @param length desired length of output keying material in bytes (0 <= length <= 255 * HashLen)
     * @return output keying material (OKM) of exact requested {@code length}
     */
    public byte[] expand(byte[] prk, byte[] info, int length) {
        if (prk == null || prk.length == 0) {
            throw new IllegalArgumentException("prk must not be null or empty");
        }
        int maxLen = algorithm.maxOutputLengthBytes();
        if (length < 0 || length > maxLen) {
            throw new IllegalArgumentException(
                    "length must be between 0 and " + maxLen + " bytes, got: " + length);
        }
        if (length == 0) {
            return EMPTY_BYTES;
        }

        byte[] effectiveInfo = (info == null) ? EMPTY_BYTES : info;
        int hashLen = algorithm.hashLengthBytes();
        int iterations = (length + hashLen - 1) / hashLen;

        byte[] okm = new byte[length];
        byte[] previousT = EMPTY_BYTES;
        int offset = 0;

        Mac mac = initMac(prk);
        for (int i = 1; i <= iterations; i++) {
            mac.reset();
            if (previousT.length > 0) {
                mac.update(previousT);
            }
            if (effectiveInfo.length > 0) {
                mac.update(effectiveInfo);
            }
            mac.update((byte) i);
            previousT = mac.doFinal();

            int toCopy = Math.min(hashLen, length - offset);
            System.arraycopy(previousT, 0, okm, offset, toCopy);
            offset += toCopy;
        }
        return okm;
    }

    /**
     * One-shot HKDF extract-then-expand key derivation.
     */
    public byte[] deriveKey(byte[] ikm, byte[] salt, byte[] info, int length) {
        byte[] prk = extract(salt, ikm);
        return expand(prk, info, length);
    }

    /**
     * One-shot HKDF extract-then-expand returning lowercase hexadecimal string.
     */
    public String deriveKeyHex(byte[] ikm, byte[] salt, byte[] info, int length) {
        return HexFormat.of().formatHex(deriveKey(ikm, salt, info, length));
    }

    private byte[] hmac(byte[] key, byte[] data) {
        Mac mac = initMac(key);
        return mac.doFinal(data);
    }

    private Mac initMac(byte[] key) {
        try {
            Mac mac = Mac.getInstance(algorithm.macAlgorithm());
            mac.init(new SecretKeySpec(key, algorithm.macAlgorithm()));
            return mac;
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Failed to initialize MAC: " + algorithm.macAlgorithm(), e);
        }
    }
}
