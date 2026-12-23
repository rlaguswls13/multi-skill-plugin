package com.msp.bin.ksuidnano;

import java.math.BigInteger;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Objects;
import java.util.Random;

/**
 * Pure Java generator and decoder for Segment KSUIDs (27-char Base62, 4-byte timestamp + 16-byte payload)
 * and URL-safe NanoIDs.
 */
public final class KsuidNanoIdCodec {

    public static final long KSUID_EPOCH = 1_400_000_000L;
    private static final String BASE62 = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz";
    private static final String NANO_ALPHABET = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ_abcdefghijklmnopqrstuvwxyz-";
    private static final BigInteger SIXTY_TWO = BigInteger.valueOf(62);
    private static final SecureRandom DEFAULT_RNG = new SecureRandom();

    public record DecodedKsuid(Instant timestamp, byte[] payload16) {}

    private KsuidNanoIdCodec() {
    }

    public static String generateKsuid(Instant timestamp, Random random) {
        Objects.requireNonNull(timestamp, "timestamp must not be null");
        Random rng = random == null ? DEFAULT_RNG : random;
        long offset = timestamp.getEpochSecond() - KSUID_EPOCH;
        if (offset < 0 || offset > 0xFFFFFFFFL) {
            throw new IllegalArgumentException("Timestamp out of KSUID range");
        }
        byte[] raw = new byte[20];
        raw[0] = (byte) ((offset >>> 24) & 0xFF);
        raw[1] = (byte) ((offset >>> 16) & 0xFF);
        raw[2] = (byte) ((offset >>> 8) & 0xFF);
        raw[3] = (byte) (offset & 0xFF);
        byte[] rand = new byte[16];
        rng.nextBytes(rand);
        System.arraycopy(rand, 0, raw, 4, 16);
        return encodeBase62Fixed27(raw);
    }

    public static DecodedKsuid decodeKsuid(String ksuid) {
        Objects.requireNonNull(ksuid, "ksuid must not be null");
        if (ksuid.length() != 27) {
            throw new IllegalArgumentException("KSUID must be 27 Base62 characters");
        }
        BigInteger val = BigInteger.ZERO;
        for (int i = 0; i < 27; i++) {
            int digit = BASE62.indexOf(ksuid.charAt(i));
            if (digit < 0) throw new IllegalArgumentException("Invalid Base62 char in KSUID");
            val = val.multiply(SIXTY_TWO).add(BigInteger.valueOf(digit));
        }
        byte[] mag = val.toByteArray();
        byte[] raw = new byte[20];
        int copyLen = Math.min(20, mag.length);
        int srcPos = Math.max(0, mag.length - 20);
        System.arraycopy(mag, srcPos, raw, 20 - copyLen, copyLen);

        long offset = ((raw[0] & 0xFFL) << 24) | ((raw[1] & 0xFFL) << 16) | ((raw[2] & 0xFFL) << 8) | (raw[3] & 0xFFL);
        byte[] payload = new byte[16];
        System.arraycopy(raw, 4, payload, 0, 16);
        return new DecodedKsuid(Instant.ofEpochSecond(KSUID_EPOCH + offset), payload);
    }

    public static String generateNanoId(int length, Random random) {
        if (length < 1) throw new IllegalArgumentException("length must be >= 1");
        Random rng = random == null ? DEFAULT_RNG : random;
        StringBuilder sb = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            sb.append(NANO_ALPHABET.charAt(rng.nextInt(NANO_ALPHABET.length())));
        }
        return sb.toString();
    }

    private static String encodeBase62Fixed27(byte[] bytes20) {
        BigInteger val = new BigInteger(1, bytes20);
        char[] out = new char[27];
        for (int i = 26; i >= 0; i--) {
            BigInteger[] qr = val.divideAndRemainder(SIXTY_TWO);
            out[i] = BASE62.charAt(qr[1].intValue());
            val = qr[0];
        }
        return new String(out);
    }
}
