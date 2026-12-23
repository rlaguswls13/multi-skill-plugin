package com.msp.crypto.pbkdf2;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

class Pbkdf2TunedHasherTest {

    @Test
    void hashAndVerifyRoundTripWithDefaultAndCustomConfig() {
        String phcDefault = Pbkdf2TunedHasher.hash("CorrectHorseBatteryStaple!");
        assertTrue(phcDefault.startsWith("$pbkdf2-sha512$i=210000$"));
        assertTrue(Pbkdf2TunedHasher.verify("CorrectHorseBatteryStaple!", phcDefault));
        assertFalse(Pbkdf2TunedHasher.verify("WrongPassword!", phcDefault));

        Pbkdf2Config custom = new Pbkdf2Config(25_000, 24, 64);
        String phcCustom = Pbkdf2TunedHasher.hash("s3cr3t-pass".toCharArray(), custom);
        assertTrue(Pbkdf2TunedHasher.verify("s3cr3t-pass".toCharArray(), phcCustom));

        Pbkdf2ParsedHash parsed = Pbkdf2TunedHasher.parse(phcCustom);
        assertEquals(25_000, parsed.iterations());
        assertEquals(24, parsed.salt().length);
        assertEquals(64, parsed.hash().length);
    }

    @Test
    void phcStringFormatAndParseMatchSpecification() {
        byte[] salt = "0123456789abcdef".getBytes(StandardCharsets.US_ASCII);
        String phc = Pbkdf2TunedHasher.hashWithSalt("my-password".toCharArray(), salt, 15_000, 32);

        String[] segments = phc.split("\\$", -1);
        assertEquals(5, segments.length);
        assertEquals("", segments[0]);
        assertEquals("pbkdf2-sha512", segments[1]);
        assertEquals("i=15000", segments[2]);

        Pbkdf2ParsedHash parsed = Pbkdf2TunedHasher.parse(phc);
        assertEquals(15_000, parsed.iterations());
        assertArrayEquals(salt, parsed.salt());
        assertEquals(32, parsed.hash().length);
    }

    @Test
    void verifyRejectsWrongPasswordTamperedHashAndMalformedPhc() {
        Pbkdf2Config fast = Pbkdf2Config.withIterations(10_000);
        String phc = Pbkdf2TunedHasher.hash("alpha-beta", fast);

        // Flip second-to-last character of hash to avoid mutating unused Base64 trailing padding bits
        int idx = phc.length() - 2;
        char c = phc.charAt(idx);
        String tampered = phc.substring(0, idx) + (c == 'A' ? 'Z' : 'A') + phc.substring(idx + 1);

        assertFalse(Pbkdf2TunedHasher.verify("alpha-beta", tampered));
        assertFalse(Pbkdf2TunedHasher.verify("alpha-beta", null));
        assertFalse(Pbkdf2TunedHasher.verify("alpha-beta", ""));
        assertFalse(Pbkdf2TunedHasher.verify("alpha-beta", "$argon2id$v=19$abc$def"));
        assertFalse(Pbkdf2TunedHasher.verify("alpha-beta", "$pbkdf2-sha512$i=abc$AAAA$BBBB"));
    }

    @Test
    void hashWithSaltIsDeterministicWhileRandomSaltProducesDistinctHashes() {
        byte[] salt = "fixed-salt-16byt".getBytes(StandardCharsets.US_ASCII);
        String first = Pbkdf2TunedHasher.hashWithSalt("repeatable".toCharArray(), salt, 12_000, 32);
        String second = Pbkdf2TunedHasher.hashWithSalt("repeatable".toCharArray(), salt, 12_000, 32);
        assertEquals(first, second);

        Pbkdf2Config fast = Pbkdf2Config.withIterations(12_000);
        String random1 = Pbkdf2TunedHasher.hash("repeatable", fast);
        String random2 = Pbkdf2TunedHasher.hash("repeatable", fast);
        assertNotEquals(random1, random2);
        assertTrue(Pbkdf2TunedHasher.verify("repeatable", random1));
        assertTrue(Pbkdf2TunedHasher.verify("repeatable", random2));
    }

    @Test
    void calibrateTargetsRequestedDurationWithinBounds() {
        Pbkdf2CalibrationResult result = Pbkdf2TunedHasher.calibrate(25, 10_000, 500_000);
        assertEquals(25L, result.targetMillis());
        assertTrue(result.recommendedIterations() >= 10_000);
        assertTrue(result.recommendedIterations() <= 500_000);
        assertTrue(result.measuredMillis() >= 1L);

        String phc = Pbkdf2TunedHasher.hash("calibrated-pass", result.toConfig());
        assertTrue(Pbkdf2TunedHasher.verify("calibrated-pass", phc));
    }

    @Test
    void needsRehashAndRejectsInvalidArguments() {
        String lowIterHash = Pbkdf2TunedHasher.hash("legacy-pass", Pbkdf2Config.withIterations(10_000));
        assertTrue(Pbkdf2TunedHasher.needsRehash(lowIterHash, 210_000));
        assertFalse(Pbkdf2TunedHasher.needsRehash(lowIterHash, 10_000));

        assertThrows(IllegalArgumentException.class, () -> new Pbkdf2Config(9_999, 16, 32));
        assertThrows(IllegalArgumentException.class, () -> new Pbkdf2Config(10_000, 8, 32));
        assertThrows(IllegalArgumentException.class, () -> new Pbkdf2Config(10_000, 16, 16));
        assertThrows(IllegalArgumentException.class, () -> Pbkdf2TunedHasher.hash((String) null));
        assertThrows(IllegalArgumentException.class, () -> Pbkdf2TunedHasher.verify((String) null, lowIterHash));
        assertThrows(IllegalArgumentException.class, () -> Pbkdf2TunedHasher.calibrate(2));
    }
}
