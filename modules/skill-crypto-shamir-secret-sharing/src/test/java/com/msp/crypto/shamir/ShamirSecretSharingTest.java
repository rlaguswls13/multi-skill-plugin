package com.msp.crypto.shamir;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class ShamirSecretSharingTest {

    @Test
    void gf256FieldInverseAndDivisionHoldForAllNonZeroElements() {
        for (int a = 1; a <= 255; a++) {
            int inv = Gf256.inv(a);
            assertEquals(1, Gf256.mul(a, inv), "a * inv(a) must be 1 for a=" + a);
            assertEquals(a, Gf256.div(Gf256.mul(a, 0x57), 0x57));
        }
        assertThrows(ArithmeticException.class, () -> Gf256.inv(0));
        assertThrows(ArithmeticException.class, () -> Gf256.div(10, 0));
    }

    @Test
    void recoversExactSecretFromEverySubsetOfThresholdShares() {
        byte[] secret = "top-secret-master-key-2026!".getBytes(StandardCharsets.UTF_8);
        List<Share> shares = ShamirSecretSharing.split(secret, 3, 5, new Random(42L));

        assertEquals(5, shares.size());

        // All C(5, 3) = 10 combinations must recover the exact secret
        for (int i = 0; i < 5; i++) {
            for (int j = i + 1; j < 5; j++) {
                for (int k = j + 1; k < 5; k++) {
                    byte[] recovered = ShamirSecretSharing.combine(
                            List.of(shares.get(i), shares.get(j), shares.get(k)));
                    assertArrayEquals(secret, recovered);
                }
            }
        }

        // More than threshold shares (4 and 5) also recover exact secret
        assertArrayEquals(secret, ShamirSecretSharing.combine(shares.subList(0, 4)));
        assertArrayEquals(secret, ShamirSecretSharing.combine(shares));
    }

    @Test
    void recoversAll256PossibleByteValuesExactly() {
        byte[] allBytes = new byte[256];
        for (int i = 0; i < 256; i++) {
            allBytes[i] = (byte) i;
        }
        List<Share> shares = ShamirSecretSharing.split(allBytes, 4, 7);
        byte[] recovered = ShamirSecretSharing.combine(
                List.of(shares.get(6), shares.get(1), shares.get(4), shares.get(0)));
        assertArrayEquals(allBytes, recovered);
    }

    @Test
    void failsAndMismatchesWithFewerThanThresholdShares() {
        byte[] secret = "cannot-be-recovered-with-two-shares".getBytes(StandardCharsets.UTF_8);
        List<Share> shares = ShamirSecretSharing.split(secret, 3, 5, new Random(99L));
        List<Share> insufficient = List.of(shares.get(0), shares.get(2));

        // Strict combine rejects insufficient shares
        assertThrows(IllegalArgumentException.class, () -> ShamirSecretSharing.combine(insufficient));

        // Raw Lagrange interpolation with < t shares yields a mismatching byte array
        byte[] wrongSecret = ShamirSecretSharing.interpolateAtZero(insufficient);
        assertFalse(Arrays.equals(secret, wrongSecret));
    }

    @Test
    void shareEncodeDecodeRoundTripReconstructsSecret() {
        byte[] secret = "kms-root-recovery-seed".getBytes(StandardCharsets.UTF_8);
        List<Share> shares = ShamirSecretSharing.split(secret, 2, 3);

        List<Share> decoded = List.of(
                Share.decode(shares.get(0).encode()),
                Share.decode(shares.get(2).encode())
        );
        assertArrayEquals(secret, ShamirSecretSharing.combine(decoded));
        assertThrows(IllegalArgumentException.class, () -> Share.decode("bad-token"));
    }

    @Test
    void rejectsInvalidParametersAndDuplicateShares() {
        byte[] secret = "abc".getBytes(StandardCharsets.UTF_8);
        assertThrows(IllegalArgumentException.class, () -> ShamirSecretSharing.split(new byte[0], 2, 3));
        assertThrows(IllegalArgumentException.class, () -> ShamirSecretSharing.split(secret, 1, 3));
        assertThrows(IllegalArgumentException.class, () -> ShamirSecretSharing.split(secret, 4, 3));
        assertThrows(IllegalArgumentException.class, () -> ShamirSecretSharing.split(secret, 2, 256));

        List<Share> shares = ShamirSecretSharing.split(secret, 2, 3);
        assertThrows(IllegalArgumentException.class,
                () -> ShamirSecretSharing.combine(List.of(shares.get(0), shares.get(0))));
    }
}
