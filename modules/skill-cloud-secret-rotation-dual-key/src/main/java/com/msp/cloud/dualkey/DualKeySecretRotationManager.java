package com.msp.cloud.dualkey;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Objects;

/**
 * Zero-downtime dual-key secret rotation manager using constant-time comparison.
 */
public final class DualKeySecretRotationManager {

    private String currentKey;
    private String previousKey;

    public DualKeySecretRotationManager(String initialKey) {
        this.currentKey = Objects.requireNonNull(initialKey, "initialKey must not be null");
        this.previousKey = null;
    }

    public synchronized String currentKey() {
        return currentKey;
    }

    public synchronized void rotate(String newKey) {
        Objects.requireNonNull(newKey, "newKey must not be null");
        this.previousKey = this.currentKey;
        this.currentKey = newKey;
    }

    public synchronized void revokePrevious() {
        this.previousKey = null;
    }

    public synchronized boolean verify(String candidate) {
        if (candidate == null) return false;
        byte[] cand = candidate.getBytes(StandardCharsets.UTF_8);
        boolean okCurrent = MessageDigest.isEqual(cand, currentKey.getBytes(StandardCharsets.UTF_8));
        boolean okPrev = previousKey != null && MessageDigest.isEqual(cand, previousKey.getBytes(StandardCharsets.UTF_8));
        return okCurrent || okPrev;
    }
}
