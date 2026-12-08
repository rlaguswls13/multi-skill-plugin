package com.msp.crypto.hotp;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

class HotpGeneratorTest {

    private static final byte[] RFC4226_SECRET = "12345678901234567890".getBytes(StandardCharsets.US_ASCII);

    @Test
    void matchesAllTenRfc4226AppendixDOfficialTestVectors() {
        String[] expected = {
                "755224", // counter 0
                "287082", // counter 1
                "359152", // counter 2
                "969429", // counter 3
                "338314", // counter 4
                "254676", // counter 5
                "287922", // counter 6
                "162583", // counter 7
                "399871", // counter 8
                "520489"  // counter 9
        };

        for (int counter = 0; counter < expected.length; counter++) {
            assertEquals(expected[counter], HotpGenerator.generate(RFC4226_SECRET, counter),
                    "Mismatch at counter=" + counter);
        }
    }

    @Test
    void verifiesWithinLookAheadWindowAndAdvancesCounter() {
        // Server is at counter 1, client pressed button twice and sends counter 3 ("969429")
        HotpVerificationResult ok = HotpGenerator.verify(RFC4226_SECRET, 1L, "969429", 5);
        assertTrue(ok.valid());
        assertEquals(3L, ok.matchedCounter());
        assertEquals(4L, ok.nextCounter());

        // Counter 9 is outside look-ahead window of 3 from counter 4
        HotpVerificationResult outOfWindow = HotpGenerator.verify(RFC4226_SECRET, 4L, "520489", 3);
        assertFalse(outOfWindow.valid());
        assertEquals(-1L, outOfWindow.matchedCounter());
        assertEquals(4L, outOfWindow.nextCounter());
    }

    @Test
    void supportsEightDigitOtpAndPreservesLeadingZeros() {
        HotpConfig config8 = new HotpConfig(HotpAlgorithm.HMAC_SHA1, 8);
        String code = HotpGenerator.generate(RFC4226_SECRET, 0L, config8);
        assertEquals(8, code.length());
        assertTrue(code.endsWith("755224"));

        // Verify deterministic leading-zero preservation by checking a range of counters
        boolean sawLeadingZero = false;
        for (long c = 0; c < 200; c++) {
            String otp = HotpGenerator.generate(RFC4226_SECRET, c);
            assertEquals(6, otp.length());
            if (otp.startsWith("0")) {
                sawLeadingZero = true;
            }
        }
        assertTrue(sawLeadingZero, "Expected at least one 6-digit OTP with leading zero in 200 samples");
    }

    @Test
    void supportsHmacSha256Extension() {
        HotpConfig sha256Config = new HotpConfig(HotpAlgorithm.HMAC_SHA256, 8);
        String code = HotpGenerator.generate(RFC4226_SECRET, 42L, sha256Config);
        assertEquals(8, code.length());
        assertTrue(code.chars().allMatch(Character::isDigit));

        HotpVerificationResult result = HotpGenerator.verify(RFC4226_SECRET, 40L, code, 5, sha256Config);
        assertTrue(result.valid());
        assertEquals(42L, result.matchedCounter());
        assertEquals(43L, result.nextCounter());
    }

    @Test
    void rejectsInvalidInputsAndMalformedCodes() {
        assertThrows(IllegalArgumentException.class, () -> HotpGenerator.generate(null, 0));
        assertThrows(IllegalArgumentException.class, () -> HotpGenerator.generate(new byte[0], 0));
        assertThrows(IllegalArgumentException.class, () -> HotpGenerator.generate(RFC4226_SECRET, -1));
        assertThrows(IllegalArgumentException.class, () -> new HotpConfig(HotpAlgorithm.HMAC_SHA1, 5));
        assertThrows(IllegalArgumentException.class, () -> new HotpConfig(HotpAlgorithm.HMAC_SHA1, 9));
        assertThrows(IllegalArgumentException.class,
                () -> HotpGenerator.verify(RFC4226_SECRET, 0, "755224", -1));

        assertFalse(HotpGenerator.verify(RFC4226_SECRET, 0, null, 2).valid());
        assertFalse(HotpGenerator.verify(RFC4226_SECRET, 0, "123", 2).valid());
        assertFalse(HotpGenerator.verify(RFC4226_SECRET, 0, "000000", 2).valid());
    }
}
