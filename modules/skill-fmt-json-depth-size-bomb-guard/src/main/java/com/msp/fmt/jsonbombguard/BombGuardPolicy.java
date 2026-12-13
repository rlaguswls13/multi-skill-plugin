package com.msp.fmt.jsonbombguard;

/**
 * Configurable resource limits enforced by {@link JsonBombGuard} before and during JSON parsing.
 */
public record BombGuardPolicy(
        int maxDepth,
        int maxTotalKeys,
        int maxStringLength,
        int maxArrayLength,
        long maxInputBytes
) {
    public BombGuardPolicy {
        if (maxDepth < 1) {
            throw new IllegalArgumentException("maxDepth must be >= 1");
        }
        if (maxTotalKeys < 0) {
            throw new IllegalArgumentException("maxTotalKeys must be >= 0");
        }
        if (maxStringLength < 0) {
            throw new IllegalArgumentException("maxStringLength must be >= 0");
        }
        if (maxArrayLength < 0) {
            throw new IllegalArgumentException("maxArrayLength must be >= 0");
        }
        if (maxInputBytes < 1) {
            throw new IllegalArgumentException("maxInputBytes must be >= 1");
        }
    }

    public static BombGuardPolicy defaults() {
        return new BombGuardPolicy(64, 10_000, 65_536, 10_000, 1_048_576L);
    }

    public static BombGuardPolicy strict() {
        return new BombGuardPolicy(16, 500, 4_096, 500, 65_536L);
    }

    public static Builder builder() {
        return new Builder();
    }

    public static final class Builder {
        private int maxDepth = 64;
        private int maxTotalKeys = 10_000;
        private int maxStringLength = 65_536;
        private int maxArrayLength = 10_000;
        private long maxInputBytes = 1_048_576L;

        public Builder maxDepth(int maxDepth) {
            this.maxDepth = maxDepth;
            return this;
        }

        public Builder maxTotalKeys(int maxTotalKeys) {
            this.maxTotalKeys = maxTotalKeys;
            return this;
        }

        public Builder maxStringLength(int maxStringLength) {
            this.maxStringLength = maxStringLength;
            return this;
        }

        public Builder maxArrayLength(int maxArrayLength) {
            this.maxArrayLength = maxArrayLength;
            return this;
        }

        public Builder maxInputBytes(long maxInputBytes) {
            this.maxInputBytes = maxInputBytes;
            return this;
        }

        public BombGuardPolicy build() {
            return new BombGuardPolicy(maxDepth, maxTotalKeys, maxStringLength, maxArrayLength, maxInputBytes);
        }
    }
}
