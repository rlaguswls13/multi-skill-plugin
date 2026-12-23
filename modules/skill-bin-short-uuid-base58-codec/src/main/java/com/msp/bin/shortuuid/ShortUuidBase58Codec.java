package com.msp.bin.shortuuid;

import java.math.BigInteger;
import java.nio.ByteBuffer;
import java.util.UUID;

/**
 * Pure Java 21 Bitcoin-alphabet Base58 encoder/decoder for compact URL-safe Short UUIDs.
 */
public final class ShortUuidBase58Codec {

    private static final String ALPHABET = "123456789ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz";
    private static final BigInteger BASE = BigInteger.valueOf(58);
    private static final int[] INDEX = new int[128];

    static {
        java.util.Arrays.fill(INDEX, -1);
        for (int i = 0; i < ALPHABET.length(); i++) {
            INDEX[ALPHABET.charAt(i)] = i;
        }
    }

    private ShortUuidBase58Codec() {}

    public static String encode(UUID uuid) {
        if (uuid == null) throw new IllegalArgumentException("UUID must not be null");
        ByteBuffer buf = ByteBuffer.allocate(16);
        buf.putLong(uuid.getMostSignificantBits());
        buf.putLong(uuid.getLeastSignificantBits());
        return encodeBytes(buf.array());
    }

    public static UUID decode(String shortUuid) {
        byte[] raw = decodeBytes(shortUuid);
        if (raw.length > 16) throw new IllegalArgumentException("Short UUID exceeds 16 bytes");
        byte[] padded = new byte[16];
        System.arraycopy(raw, 0, padded, 16 - raw.length, raw.length);
        ByteBuffer buf = ByteBuffer.wrap(padded);
        return new UUID(buf.getLong(), buf.getLong());
    }

    public static String encodeBytes(byte[] bytes) {
        int zeros = 0;
        while (zeros < bytes.length && bytes[zeros] == 0) zeros++;
        BigInteger num = new BigInteger(1, bytes);
        StringBuilder sb = new StringBuilder();
        while (num.signum() > 0) {
            BigInteger[] dr = num.divideAndRemainder(BASE);
            sb.append(ALPHABET.charAt(dr[1].intValue()));
            num = dr[0];
        }
        for (int i = 0; i < zeros; i++) sb.append(ALPHABET.charAt(0));
        return sb.reverse().toString();
    }

    public static byte[] decodeBytes(String encoded) {
        if (encoded == null || encoded.isEmpty()) throw new IllegalArgumentException("Base58 string must not be empty");
        int zeros = 0;
        while (zeros < encoded.length() && encoded.charAt(zeros) == ALPHABET.charAt(0)) zeros++;
        BigInteger num = BigInteger.ZERO;
        for (int i = zeros; i < encoded.length(); i++) {
            char c = encoded.charAt(i);
            int digit = c < 128 ? INDEX[c] : -1;
            if (digit < 0) throw new IllegalArgumentException("Invalid Base58 character: " + c);
            num = num.multiply(BASE).add(BigInteger.valueOf(digit));
        }
        byte[] mag = num.signum() == 0 ? new byte[0] : num.toByteArray();
        int start = (mag.length > 0 && mag[0] == 0) ? 1 : 0;
        byte[] out = new byte[zeros + (mag.length - start)];
        System.arraycopy(mag, start, out, zeros, mag.length - start);
        return out;
    }
}
