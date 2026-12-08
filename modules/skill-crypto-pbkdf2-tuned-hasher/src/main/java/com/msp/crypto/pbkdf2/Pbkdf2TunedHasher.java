package com.msp.crypto.pbkdf2;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;

/**
 * Pure Java 21 {@code PBKDF2WithHmacSHA512} password hasher with self-tuning iteration calibration,
 * PHC-style string encoding ({@code $pbkdf2-sha512$i=210000$<salt>$<hash>}), and constant-time verification.
 */
public final class Pbkdf2TunedHasher {

    public static final String ALGORITHM = "PBKDF2WithHmacSHA512";
    public static final String PHC_ID = "pbkdf2-sha512";

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final Base64.Encoder B64_ENCODER = Base64.getEncoder().withoutPadding();
    private static final Base64.Decoder B64_DECODER = Base64.getDecoder();

    private Pbkdf2TunedHasher() {
    }

    public static String hash(String password) {
        if (password == null) {
            throw new IllegalArgumentException("password must not be null");
        }
        char[] chars = password.toCharArray();
        try {
            return hash(chars, Pbkdf2Config.defaultConfig());
        } finally {
            Arrays.fill(chars, '\0');
        }
    }

    public static String hash(char[] password) {
        return hash(password, Pbkdf2Config.defaultConfig());
    }

    public static String hash(String password, Pbkdf2Config config) {
        if (password == null) {
            throw new IllegalArgumentException("password must not be null");
        }
        char[] chars = password.toCharArray();
        try {
            return hash(chars, config);
        } finally {
            Arrays.fill(chars, '\0');
        }
    }

    public static String hash(char[] password, Pbkdf2Config config) {
        if (password == null) {
            throw new IllegalArgumentException("password must not be null");
        }
        if (config == null) {
            throw new IllegalArgumentException("config must not be null");
        }
        byte[] salt = new byte[config.saltLengthBytes()];
        SECURE_RANDOM.nextBytes(salt);
        return hashWithSalt(password, salt, config.iterations(), config.hashLengthBytes());
    }

    public static String hashWithSalt(char[] password, byte[] salt, int iterations, int hashLengthBytes) {
        if (password == null) {
            throw new IllegalArgumentException("password must not be null");
        }
        if (salt == null || salt.length < Pbkdf2Config.MIN_SALT_LENGTH_BYTES) {
            throw new IllegalArgumentException(
                    "salt must be at least " + Pbkdf2Config.MIN_SALT_LENGTH_BYTES + " bytes");
        }
        if (iterations < Pbkdf2Config.MIN_ITERATIONS || iterations > Pbkdf2Config.MAX_ITERATIONS) {
            throw new IllegalArgumentException(
                    "iterations must be between " + Pbkdf2Config.MIN_ITERATIONS + " and " + Pbkdf2Config.MAX_ITERATIONS);
        }
        if (hashLengthBytes < Pbkdf2Config.MIN_HASH_LENGTH_BYTES) {
            throw new IllegalArgumentException(
                    "hashLengthBytes must be at least " + Pbkdf2Config.MIN_HASH_LENGTH_BYTES);
        }
        byte[] derived = derive(password, salt, iterations, hashLengthBytes);
        try {
            return formatPhc(iterations, salt, derived);
        } finally {
            Arrays.fill(derived, (byte) 0);
        }
    }

    public static boolean verify(String password, String phcHash) {
        if (password == null) {
            throw new IllegalArgumentException("password must not be null");
        }
        char[] chars = password.toCharArray();
        try {
            return verify(chars, phcHash);
        } finally {
            Arrays.fill(chars, '\0');
        }
    }

    public static boolean verify(char[] password, String phcHash) {
        if (password == null) {
            throw new IllegalArgumentException("password must not be null");
        }
        if (phcHash == null || phcHash.isBlank()) {
            return false;
        }
        Pbkdf2ParsedHash parsed;
        try {
            parsed = parse(phcHash);
        } catch (IllegalArgumentException ex) {
            return false;
        }
        byte[] expected = parsed.hash();
        byte[] actual = derive(password, parsed.salt(), parsed.iterations(), expected.length);
        try {
            return MessageDigest.isEqual(expected, actual);
        } finally {
            Arrays.fill(actual, (byte) 0);
        }
    }

    public static boolean needsRehash(String phcHash, int minIterations) {
        if (minIterations < Pbkdf2Config.MIN_ITERATIONS) {
            throw new IllegalArgumentException("minIterations must be >= " + Pbkdf2Config.MIN_ITERATIONS);
        }
        Pbkdf2ParsedHash parsed = parse(phcHash);
        return parsed.iterations() < minIterations;
    }

    public static Pbkdf2ParsedHash parse(String phcHash) {
        if (phcHash == null || !phcHash.startsWith("$")) {
            throw new IllegalArgumentException("Invalid PHC hash format");
        }
        String[] parts = phcHash.split("\\$", -1);
        // Expected: ["", "pbkdf2-sha512", "i=<iterations>", "<salt>", "<hash>"]
        if (parts.length != 5 || !PHC_ID.equals(parts[1]) || !parts[2].startsWith("i=")) {
            throw new IllegalArgumentException("Unsupported or malformed PHC string: expected $" + PHC_ID + "$i=<iter>$<salt>$<hash>");
        }
        int iterations;
        try {
            iterations = Integer.parseInt(parts[2].substring(2));
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("Invalid iteration count in PHC string", ex);
        }
        if (iterations < 1 || iterations > Pbkdf2Config.MAX_ITERATIONS) {
            throw new IllegalArgumentException("Iteration count out of bounds: " + iterations);
        }
        if (parts[3].isEmpty() || parts[4].isEmpty()) {
            throw new IllegalArgumentException("Salt and hash segments must not be empty");
        }
        byte[] salt;
        byte[] hash;
        try {
            salt = B64_DECODER.decode(parts[3]);
            hash = B64_DECODER.decode(parts[4]);
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("Invalid Base64 encoding in PHC string", ex);
        }
        if (salt.length == 0 || hash.length == 0) {
            throw new IllegalArgumentException("Decoded salt and hash must not be empty");
        }
        return new Pbkdf2ParsedHash(iterations, salt, hash);
    }

    /**
     * Benchmarks the local JVM/CPU and recommends an iteration count calibrated to {@code targetMillis}.
     */
    public static Pbkdf2CalibrationResult calibrate(long targetMillis) {
        return calibrate(targetMillis, Pbkdf2Config.MIN_ITERATIONS, Pbkdf2Config.MAX_ITERATIONS);
    }

    /**
     * Benchmarks the local JVM/CPU and recommends an iteration count clamped to
     * {@code [minIterations, maxIterations]} for {@code targetMillis}.
     */
    public static Pbkdf2CalibrationResult calibrate(long targetMillis, int minIterations, int maxIterations) {
        if (targetMillis < 5) {
            throw new IllegalArgumentException("targetMillis must be at least 5ms, got " + targetMillis);
        }
        if (minIterations < Pbkdf2Config.MIN_ITERATIONS) {
            throw new IllegalArgumentException("minIterations must be >= " + Pbkdf2Config.MIN_ITERATIONS);
        }
        if (maxIterations < minIterations || maxIterations > Pbkdf2Config.MAX_ITERATIONS) {
            throw new IllegalArgumentException(
                    "maxIterations must be between " + minIterations + " and " + Pbkdf2Config.MAX_ITERATIONS);
        }

        char[] probePassword = "calibration-probe-password".toCharArray();
        byte[] probeSalt = new byte[Pbkdf2Config.DEFAULT_SALT_LENGTH_BYTES];
        SECURE_RANDOM.nextBytes(probeSalt);

        // Warmup JIT
        derive(probePassword, probeSalt, 5_000, Pbkdf2Config.DEFAULT_HASH_LENGTH_BYTES);

        int probeIterations = 20_000;
        long startNanos = System.nanoTime();
        derive(probePassword, probeSalt, probeIterations, Pbkdf2Config.DEFAULT_HASH_LENGTH_BYTES);
        long elapsedNanos = Math.max(1L, System.nanoTime() - startNanos);

        double targetNanos = targetMillis * 1_000_000.0;
        double scaled = (probeIterations * targetNanos) / elapsedNanos;
        long rounded = Math.round(scaled / 1_000.0) * 1_000L;
        int recommended = (int) Math.max(minIterations, Math.min(maxIterations, rounded));

        long verifyStart = System.nanoTime();
        derive(probePassword, probeSalt, recommended, Pbkdf2Config.DEFAULT_HASH_LENGTH_BYTES);
        long measuredMillis = Math.max(1L, (System.nanoTime() - verifyStart) / 1_000_000L);

        Arrays.fill(probePassword, '\0');
        return new Pbkdf2CalibrationResult(recommended, targetMillis, measuredMillis);
    }

    private static String formatPhc(int iterations, byte[] salt, byte[] derived) {
        return "$" + PHC_ID + "$i=" + iterations + "$" + B64_ENCODER.encodeToString(salt)
                + "$" + B64_ENCODER.encodeToString(derived);
    }

    private static byte[] derive(char[] password, byte[] salt, int iterations, int hashLengthBytes) {
        PBEKeySpec spec = new PBEKeySpec(password, salt, iterations, hashLengthBytes * 8);
        try {
            SecretKeyFactory factory = SecretKeyFactory.getInstance(ALGORITHM);
            return factory.generateSecret(spec).getEncoded();
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("Failed to derive PBKDF2-HMAC-SHA512 key", ex);
        } finally {
            spec.clearPassword();
        }
    }
}
