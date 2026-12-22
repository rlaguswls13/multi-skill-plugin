package com.msp.crypto.zeroizer;

import java.util.Arrays;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Function;

/**
 * AutoCloseable guard that immediately zeroes sensitive {@code byte[]} and {@code char[]} buffers
 * upon {@link #close()} to minimize secret residency time in JVM heap memory.
 */
public final class SecretZeroizerGuard {

    private SecretZeroizerGuard() {}

    public static final class ByteSecret implements AutoCloseable {
        private final byte[] buffer;
        private final AtomicBoolean closed = new AtomicBoolean(false);

        private ByteSecret(byte[] buffer) {
            this.buffer = buffer;
        }

        public static ByteSecret wrap(byte[] secret) {
            Objects.requireNonNull(secret, "secret cannot be null");
            return new ByteSecret(secret);
        }

        public static ByteSecret copyOf(byte[] secret) {
            Objects.requireNonNull(secret, "secret cannot be null");
            return new ByteSecret(Arrays.copyOf(secret, secret.length));
        }

        public byte[] expose() {
            if (closed.get()) {
                throw new IllegalStateException("Secret buffer has already been zeroized");
            }
            return buffer;
        }

        public int length() {
            return buffer.length;
        }

        public boolean isZeroized() {
            return closed.get();
        }

        @Override
        public void close() {
            if (closed.compareAndSet(false, true)) {
                Arrays.fill(buffer, (byte) 0);
            }
        }
    }

    public static final class CharSecret implements AutoCloseable {
        private final char[] buffer;
        private final AtomicBoolean closed = new AtomicBoolean(false);

        private CharSecret(char[] buffer) {
            this.buffer = buffer;
        }

        public static CharSecret wrap(char[] secret) {
            Objects.requireNonNull(secret, "secret cannot be null");
            return new CharSecret(secret);
        }

        public static CharSecret copyOf(char[] secret) {
            Objects.requireNonNull(secret, "secret cannot be null");
            return new CharSecret(Arrays.copyOf(secret, secret.length));
        }

        public char[] expose() {
            if (closed.get()) {
                throw new IllegalStateException("Secret buffer has already been zeroized");
            }
            return buffer;
        }

        public int length() {
            return buffer.length;
        }

        public boolean isZeroized() {
            return closed.get();
        }

        @Override
        public void close() {
            if (closed.compareAndSet(false, true)) {
                Arrays.fill(buffer, '\0');
            }
        }
    }

    public static <R> R withByteSecret(byte[] secret, Function<byte[], R> action) {
        Objects.requireNonNull(action, "action cannot be null");
        try (ByteSecret guard = ByteSecret.wrap(secret)) {
            return action.apply(guard.expose());
        }
    }

    public static <R> R withCharSecret(char[] secret, Function<char[], R> action) {
        Objects.requireNonNull(action, "action cannot be null");
        try (CharSecret guard = CharSecret.wrap(secret)) {
            return action.apply(guard.expose());
        }
    }

    public static void wipe(byte[] data) {
        if (data != null) {
            Arrays.fill(data, (byte) 0);
        }
    }

    public static void wipe(char[] data) {
        if (data != null) {
            Arrays.fill(data, '\0');
        }
    }
}
