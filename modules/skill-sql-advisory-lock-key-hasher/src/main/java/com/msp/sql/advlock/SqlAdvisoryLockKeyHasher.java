package com.msp.sql.advlock;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Objects;

/**
 * Pure Java 21 deterministic string -> 64-bit / dual 32-bit DB advisory lock key hasher.
 */
public final class SqlAdvisoryLockKeyHasher {

    public record DualLockKey(int classId, int objectId) {
    }

    private SqlAdvisoryLockKeyHasher() {
    }

    public static long toLockKey64(String lockName) {
        return ByteBuffer.wrap(digest(lockName)).getLong(0);
    }

    public static DualLockKey toDualLockKey(String namespace, String resourceId) {
        Objects.requireNonNull(namespace, "namespace must not be null");
        Objects.requireNonNull(resourceId, "resourceId must not be null");
        int classId = ByteBuffer.wrap(digest(namespace)).getInt(0);
        int objectId = ByteBuffer.wrap(digest(resourceId)).getInt(0);
        return new DualLockKey(classId, objectId);
    }

    private static byte[] digest(String text) {
        Objects.requireNonNull(text, "lock name must not be null");
        if (text.isBlank()) {
            throw new IllegalArgumentException("lock name must not be blank");
        }
        try {
            return MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
