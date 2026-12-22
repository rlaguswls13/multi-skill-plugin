package com.msp.crypto.fpe;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.math.BigInteger;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.Arrays;
import java.util.Objects;

/**
 * Balanced Feistel network Format-Preserving Encryption (FPE-Lite) using HMAC-SHA256 round functions
 * over arbitrary fixed alphabets (e.g., decimal digits, alphanumeric IDs) with tweak support.
 */
public final class FormatPreservingFeistel {

    public static final String DIGITS = "0123456789";
    public static final String ALPHANUMERIC_UPPER = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ";

    private static final int ROUNDS = 8;
    private final byte[] key;

    public FormatPreservingFeistel(byte[] key) {
        Objects.requireNonNull(key, "key cannot be null");
        if (key.length < 16) {
            throw new IllegalArgumentException("key must be at least 16 bytes");
        }
        this.key = Arrays.copyOf(key, key.length);
    }

    public String encryptDigits(String digits, String tweak) {
        return encrypt(digits, DIGITS, tweak);
    }

    public String decryptDigits(String ciphertext, String tweak) {
        return decrypt(ciphertext, DIGITS, tweak);
    }

    public String encrypt(String plaintext, String alphabet, String tweak) {
        return transform(plaintext, alphabet, tweak, true);
    }

    public String decrypt(String ciphertext, String alphabet, String tweak) {
        return transform(ciphertext, alphabet, tweak, false);
    }

    private String transform(String input, String alphabet, String tweak, boolean encrypt) {
        Objects.requireNonNull(input, "input cannot be null");
        Objects.requireNonNull(alphabet, "alphabet cannot be null");
        if (input.length() < 2) {
            throw new IllegalArgumentException("input length must be at least 2");
        }
        if (alphabet.length() < 2) {
            throw new IllegalArgumentException("alphabet length must be at least 2");
        }
        int radix = alphabet.length();
        int n = input.length();
        int leftLen = n / 2;
        int rightLen = n - leftLen;

        BigInteger leftMod = BigInteger.valueOf(radix).pow(leftLen);
        BigInteger rightMod = BigInteger.valueOf(radix).pow(rightLen);

        BigInteger left = decode(input.substring(0, leftLen), alphabet);
        BigInteger right = decode(input.substring(leftLen), alphabet);
        byte[] tweakBytes = (tweak == null ? "" : tweak).getBytes(StandardCharsets.UTF_8);

        if (encrypt) {
            for (int r = 0; r < ROUNDS; r++) {
                BigInteger mod = (r % 2 == 0) ? leftMod : rightMod;
                BigInteger f = roundFunction(r, right, tweakBytes, mod);
                BigInteger nextRight = left.add(f).mod(mod);
                left = right;
                right = nextRight;
            }
        } else {
            for (int r = ROUNDS - 1; r >= 0; r--) {
                BigInteger mod = (r % 2 == 0) ? leftMod : rightMod;
                BigInteger prevRight = left;
                BigInteger f = roundFunction(r, prevRight, tweakBytes, mod);
                BigInteger prevLeft = right.subtract(f).mod(mod);
                left = prevLeft;
                right = prevRight;
            }
        }

        return encode(left, leftLen, alphabet) + encode(right, rightLen, alphabet);
    }

    private BigInteger roundFunction(int round, BigInteger value, byte[] tweak, BigInteger modulus) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(key, "HmacSHA256"));
            mac.update(ByteBuffer.allocate(4).putInt(round).array());
            mac.update((byte) 0x1F);
            mac.update(tweak);
            mac.update((byte) 0x1F);
            mac.update(value.toByteArray());
            byte[] digest = mac.doFinal();
            return new BigInteger(1, digest).mod(modulus);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HMAC-SHA256 unavailable", e);
        }
    }

    private static BigInteger decode(String s, String alphabet) {
        BigInteger base = BigInteger.valueOf(alphabet.length());
        BigInteger acc = BigInteger.ZERO;
        for (int i = 0; i < s.length(); i++) {
            int idx = alphabet.indexOf(s.charAt(i));
            if (idx < 0) {
                throw new IllegalArgumentException("Character not in alphabet: " + s.charAt(i));
            }
            acc = acc.multiply(base).add(BigInteger.valueOf(idx));
        }
        return acc;
    }

    private static String encode(BigInteger value, int length, String alphabet) {
        BigInteger base = BigInteger.valueOf(alphabet.length());
        char[] out = new char[length];
        BigInteger cur = value;
        for (int i = length - 1; i >= 0; i--) {
            BigInteger[] qr = cur.divideAndRemainder(base);
            out[i] = alphabet.charAt(qr[1].intValue());
            cur = qr[0];
        }
        return new String(out);
    }
}
