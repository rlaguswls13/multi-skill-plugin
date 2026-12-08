package com.msp.bin.uuidv7;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Pure Java 21 RFC 9562 UUIDv7 (time-ordered monotonic) and UUIDv8 (custom layout)
 * generator, timestamp extractor, and 16-byte binary codec.
 */
public final class UuidV7V8Codec {

    private static final long MAX_48_BIT = 0xFFFF_FFFF_FFFFL;
    private static final int MAX_12_BIT = 0xFFF;
    private static final long MAX_62_BIT = 0x3FFF_FFFF_FFFF_FFFFL;
    private static final long VARIANT_2_MASK = 0x8000_0000_0000_0000L;
    private static final long VARIANT_CLEAR_MASK = 0x3FFF_FFFF_FFFF_FFFFL;

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final Object LOCK = new Object();
    private static long lastTimestampMs = -1L;
    private static int sequence = 0;

    private UuidV7V8Codec() {
    }

    /**
     * Generates a thread-safe, strictly monotonic RFC 9562 UUIDv7 using the current Unix epoch millisecond clock.
     *
     * <p>Layout: 48-bit {@code unix_ts_ms} | 4-bit version ({@code 0111}) | 12-bit monotonic sequence |
     * 2-bit variant ({@code 10}) | 62-bit cryptographic random bits.</p>
     */
    public static UUID generateV7() {
        long tsMs;
        int seq;
        synchronized (LOCK) {
            long now = System.currentTimeMillis();
            if (now > lastTimestampMs) {
                lastTimestampMs = now;
                // Start fresh ms with 0 to allow up to 4096 monotonic IDs per millisecond
                sequence = 0;
            } else {
                sequence++;
                if (sequence > MAX_12_BIT) {
                    lastTimestampMs++;
                    sequence = 0;
                }
            }
            tsMs = lastTimestampMs;
            seq = sequence;
        }

        long randB = RANDOM.nextLong() & VARIANT_CLEAR_MASK;
        return assembleV7(tsMs, seq, randB);
    }

    /**
     * Generates an RFC 9562 UUIDv7 for an explicit 48-bit Unix epoch millisecond timestamp
     * with random {@code rand_a} (12-bit) and {@code rand_b} (62-bit) fields.
     */
    public static UUID generateV7(long epochMillis) {
        if (epochMillis < 0L || epochMillis > MAX_48_BIT) {
            throw new IllegalArgumentException(
                    "epochMillis must be within 48-bit unsigned range [0, " + MAX_48_BIT + "], got: " + epochMillis);
        }
        int randA = RANDOM.nextInt(MAX_12_BIT + 1);
        long randB = RANDOM.nextLong() & VARIANT_CLEAR_MASK;
        return assembleV7(epochMillis, randA, randB);
    }

    /**
     * Extracts the 48-bit Unix epoch millisecond timestamp from an RFC 9562 UUIDv7.
     *
     * @throws IllegalArgumentException if {@code uuid} is not version 7
     */
    public static long extractTimestampMillis(UUID uuid) {
        Objects.requireNonNull(uuid, "uuid must not be null");
        if (uuid.version() != 7) {
            throw new IllegalArgumentException("Expected UUID version 7, got version " + uuid.version());
        }
        return uuid.getMostSignificantBits() >>> 16;
    }

    /**
     * Extracts the timestamp of a UUIDv7 as a {@link java.time.Instant}.
     */
    public static Instant extractInstant(UUID uuid) {
        return Instant.ofEpochMilli(extractTimestampMillis(uuid));
    }

    /**
     * Builds an RFC 9562 UUIDv8 from explicit {@code custom_a} (48 bits), {@code custom_b} (12 bits),
     * and {@code custom_c} (62 bits) fields, automatically setting version=8 and variant=2.
     */
    public static UUID buildV8(long customA48, int customB12, long customC62) {
        if (customA48 < 0L || customA48 > MAX_48_BIT) {
            throw new IllegalArgumentException("customA48 must fit in 48 unsigned bits, got: " + customA48);
        }
        if (customB12 < 0 || customB12 > MAX_12_BIT) {
            throw new IllegalArgumentException("customB12 must fit in 12 unsigned bits, got: " + customB12);
        }
        if (customC62 < 0L || customC62 > MAX_62_BIT) {
            throw new IllegalArgumentException("customC62 must fit in 62 unsigned bits, got: " + customC62);
        }
        long msb = (customA48 << 16) | 0x8000L | (customB12 & 0xFFFL);
        long lsb = VARIANT_2_MASK | (customC62 & VARIANT_CLEAR_MASK);
        return new UUID(msb, lsb);
    }

    /**
     * Builds an RFC 9562 UUIDv8 from 16 arbitrary custom bytes, setting the version nibble (byte 6 high nibble)
     * to {@code 0x8} and the variant bits (byte 8 top 2 bits) to {@code 0b10}.
     */
    public static UUID buildV8FromBytes(byte[] custom16Bytes) {
        Objects.requireNonNull(custom16Bytes, "custom16Bytes must not be null");
        if (custom16Bytes.length != 16) {
            throw new IllegalArgumentException("UUIDv8 requires exactly 16 bytes, got: " + custom16Bytes.length);
        }
        byte[] copy = custom16Bytes.clone();
        copy[6] = (byte) ((copy[6] & 0x0F) | 0x80); // version 8
        copy[8] = (byte) ((copy[8] & 0x3F) | 0x80); // RFC 9562 variant 10xx
        return fromBytes(copy);
    }

    /**
     * Returns {@code true} if the UUID is RFC 9562 version 7 and variant 2.
     */
    public static boolean isV7(UUID uuid) {
        return uuid != null && uuid.version() == 7 && uuid.variant() == 2;
    }

    /**
     * Returns {@code true} if the UUID is RFC 9562 version 8 and variant 2.
     */
    public static boolean isV8(UUID uuid) {
        return uuid != null && uuid.version() == 8 && uuid.variant() == 2;
    }

    /**
     * Serializes a {@link UUID} into its standard 16-byte big-endian binary representation.
     */
    public static byte[] toBytes(UUID uuid) {
        Objects.requireNonNull(uuid, "uuid must not be null");
        byte[] out = new byte[16];
        long msb = uuid.getMostSignificantBits();
        long lsb = uuid.getLeastSignificantBits();
        for (int i = 7; i >= 0; i--) {
            out[i] = (byte) (msb & 0xFF);
            msb >>>= 8;
        }
        for (int i = 15; i >= 8; i--) {
            out[i] = (byte) (lsb & 0xFF);
            lsb >>>= 8;
        }
        return out;
    }

    /**
     * Deserializes a 16-byte big-endian binary array into a {@link UUID}.
     */
    public static UUID fromBytes(byte[] bytes) {
        Objects.requireNonNull(bytes, "bytes must not be null");
        if (bytes.length != 16) {
            throw new IllegalArgumentException("UUID binary representation must be 16 bytes, got: " + bytes.length);
        }
        long msb = 0L;
        long lsb = 0L;
        for (int i = 0; i < 8; i++) {
            msb = (msb << 8) | (bytes[i] & 0xFFL);
        }
        for (int i = 8; i < 16; i++) {
            lsb = (lsb << 8) | (bytes[i] & 0xFFL);
        }
        return new UUID(msb, lsb);
    }

    private static UUID assembleV7(long tsMs, int seq12, long randB62) {
        long msb = (tsMs << 16) | 0x7000L | (seq12 & 0xFFFL);
        long lsb = VARIANT_2_MASK | (randB62 & VARIANT_CLEAR_MASK);
        return new UUID(msb, lsb);
    }
}
