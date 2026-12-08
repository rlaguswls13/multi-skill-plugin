package com.msp.crypto.shamir;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Random;
import java.util.Set;

/**
 * Pure Java 21 Shamir's Secret Sharing (t, n) over GF(256).
 * Splits arbitrary byte secrets into {@code n} shares such that any {@code t} shares
 * reconstruct the exact secret via Lagrange interpolation at x = 0.
 */
public final class ShamirSecretSharing {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private ShamirSecretSharing() {
    }

    /**
     * Splits a secret into {@code totalShares} shares with recovery {@code threshold} using {@link SecureRandom}.
     */
    public static List<Share> split(byte[] secret, int threshold, int totalShares) {
        return split(secret, threshold, totalShares, SECURE_RANDOM);
    }

    /**
     * Splits a secret using a caller-supplied {@link Random} (useful for deterministic tests).
     */
    public static List<Share> split(byte[] secret, int threshold, int totalShares, Random random) {
        if (secret == null || secret.length == 0) {
            throw new IllegalArgumentException("secret must not be null or empty");
        }
        if (threshold < 2 || threshold > 255) {
            throw new IllegalArgumentException("threshold must be between 2 and 255, got: " + threshold);
        }
        if (totalShares < threshold || totalShares > 255) {
            throw new IllegalArgumentException(
                    "totalShares must be between threshold (" + threshold + ") and 255, got: " + totalShares);
        }
        Objects.requireNonNull(random, "random must not be null");

        byte[][] shareBytes = new byte[totalShares][secret.length];
        byte[] coefficients = new byte[threshold];

        for (int bytePos = 0; bytePos < secret.length; bytePos++) {
            random.nextBytes(coefficients);
            coefficients[0] = secret[bytePos];

            for (int shareIdx = 0; shareIdx < totalShares; shareIdx++) {
                int x = shareIdx + 1;
                shareBytes[shareIdx][bytePos] = (byte) evaluatePolynomial(coefficients, x);
            }
        }

        List<Share> shares = new ArrayList<>(totalShares);
        for (int i = 0; i < totalShares; i++) {
            shares.add(new Share(i + 1, shareBytes[i], threshold, totalShares));
        }
        return List.copyOf(shares);
    }

    /**
     * Reconstructs the original secret from at least {@code threshold} distinct shares.
     *
     * @throws IllegalArgumentException if fewer than {@code threshold} shares are provided,
     *                                  indices are duplicated, or share lengths/thresholds conflict
     */
    public static byte[] combine(List<Share> shares) {
        validateShares(shares, true);
        return interpolateAtZero(shares);
    }

    /**
     * Performs raw Lagrange interpolation at x = 0 without enforcing {@code shares.size() >= threshold}.
     * Provided for auditing/testing that fewer than {@code t} shares cannot reconstruct the secret.
     */
    public static byte[] interpolateAtZero(List<Share> shares) {
        validateShares(shares, false);

        int count = shares.size();
        int secretLen = shares.get(0).data().length;
        int[] xs = new int[count];
        byte[][] ys = new byte[count][];
        for (int i = 0; i < count; i++) {
            Share s = shares.get(i);
            xs[i] = s.index();
            ys[i] = s.data();
        }

        // Precompute Lagrange basis polynomials evaluated at x = 0:
        // L_i(0) = prod_{j != i} (0 - x_j) / (x_i - x_j) = prod_{j != i} x_j / (x_i ^ x_j)
        int[] lagrangeAtZero = new int[count];
        for (int i = 0; i < count; i++) {
            int basis = 1;
            for (int j = 0; j < count; j++) {
                if (i == j) continue;
                int num = xs[j];
                int den = Gf256.sub(xs[i], xs[j]);
                basis = Gf256.mul(basis, Gf256.div(num, den));
            }
            lagrangeAtZero[i] = basis;
        }

        byte[] recovered = new byte[secretLen];
        for (int bytePos = 0; bytePos < secretLen; bytePos++) {
            int acc = 0;
            for (int i = 0; i < count; i++) {
                int y = ys[i][bytePos] & 0xFF;
                acc = Gf256.add(acc, Gf256.mul(y, lagrangeAtZero[i]));
            }
            recovered[bytePos] = (byte) acc;
        }
        return recovered;
    }

    private static int evaluatePolynomial(byte[] coefficients, int x) {
        int result = 0;
        for (int i = coefficients.length - 1; i >= 0; i--) {
            result = Gf256.add(Gf256.mul(result, x), coefficients[i] & 0xFF);
        }
        return result;
    }

    private static void validateShares(List<Share> shares, boolean enforceThreshold) {
        if (shares == null || shares.isEmpty()) {
            throw new IllegalArgumentException("shares must not be null or empty");
        }
        Share first = Objects.requireNonNull(shares.get(0), "share must not be null");
        int expectedLen = first.data().length;
        int expectedThreshold = first.threshold();

        if (enforceThreshold && shares.size() < expectedThreshold) {
            throw new IllegalArgumentException(
                    "Insufficient shares: need at least " + expectedThreshold + ", got " + shares.size());
        }

        Set<Integer> seenIndices = new HashSet<>();
        for (Share share : shares) {
            Objects.requireNonNull(share, "share must not be null");
            if (!seenIndices.add(share.index())) {
                throw new IllegalArgumentException("Duplicate share index: " + share.index());
            }
            if (share.data().length != expectedLen) {
                throw new IllegalArgumentException("All shares must have identical data length");
            }
            if (enforceThreshold && share.threshold() != expectedThreshold) {
                throw new IllegalArgumentException("Shares have mismatched threshold metadata");
            }
        }
    }
}
