package com.msp.crypto.drbg;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Objects;

/**
 * Pure Java 21 thread-safe SecureRandom wrapper with configurable call/byte reseeding policy.
 */
public final class ReseedingSecureRandomPool {

    private final long maxCallsBeforeReseed;
    private final long maxBytesBeforeReseed;
    private final Runnable onReseedHook;
    private SecureRandom random;
    private long callsSinceReseed;
    private long bytesSinceReseed;
    private long reseedCount;

    public ReseedingSecureRandomPool(long maxCallsBeforeReseed, long maxBytesBeforeReseed) {
        this(maxCallsBeforeReseed, maxBytesBeforeReseed, new SecureRandom(), null);
    }

    public ReseedingSecureRandomPool(
            long maxCallsBeforeReseed, long maxBytesBeforeReseed, SecureRandom initialRandom, Runnable onReseedHook) {
        if (maxCallsBeforeReseed <= 0 || maxBytesBeforeReseed <= 0) {
            throw new IllegalArgumentException("Reseed thresholds must be positive");
        }
        this.maxCallsBeforeReseed = maxCallsBeforeReseed;
        this.maxBytesBeforeReseed = maxBytesBeforeReseed;
        this.random = Objects.requireNonNull(initialRandom, "initialRandom must not be null");
        this.onReseedHook = onReseedHook;
    }

    public synchronized byte[] nextBytes(int length) {
        if (length < 0) {
            throw new IllegalArgumentException("length must be non-negative");
        }
        if (callsSinceReseed >= maxCallsBeforeReseed || bytesSinceReseed + length > maxBytesBeforeReseed) {
            reseed();
        }
        byte[] buf = new byte[length];
        random.nextBytes(buf);
        callsSinceReseed++;
        bytesSinceReseed += length;
        return buf;
    }

    public String nextHex(int byteLength) {
        return HexFormat.of().formatHex(nextBytes(byteLength));
    }

    public String nextBase64Url(int byteLength) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(nextBytes(byteLength));
    }

    public synchronized void reseed() {
        byte[] freshSeed = SecureRandom.getSeed(32);
        random.setSeed(freshSeed);
        callsSinceReseed = 0;
        bytesSinceReseed = 0;
        reseedCount++;
        if (onReseedHook != null) {
            onReseedHook.run();
        }
    }

    public synchronized long reseedCount() {
        return reseedCount;
    }
}
