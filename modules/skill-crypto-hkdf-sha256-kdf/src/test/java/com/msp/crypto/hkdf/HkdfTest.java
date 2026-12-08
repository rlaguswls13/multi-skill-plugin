package com.msp.crypto.hkdf;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.HexFormat;

import static org.junit.jupiter.api.Assertions.*;

class HkdfTest {

    private static final HexFormat HEX = HexFormat.of();

    @Test
    void rfc5869TestCase1Sha256Basic() {
        byte[] ikm = HEX.parseHex("0b0b0b0b0b0b0b0b0b0b0b0b0b0b0b0b0b0b0b0b0b0b");
        byte[] salt = HEX.parseHex("000102030405060708090a0b0c");
        byte[] info = HEX.parseHex("f0f1f2f3f4f5f6f7f8f9");

        Hkdf hkdf = Hkdf.sha256();
        byte[] prk = hkdf.extract(salt, ikm);
        byte[] okm = hkdf.expand(prk, info, 42);

        assertEquals(
                "077709362c2e32df0ddc3f0dc47bba6390b6c73bb50f9c3122ec844ad7c2b3e5",
                HEX.formatHex(prk));
        assertEquals(
                "3cb25f25faacd57a90434f64d0362f2a2d2d0a90cf1a5a4c5db02d56ecc4c5bf34007208d5b887185865",
                HEX.formatHex(okm));
        assertEquals(HEX.formatHex(okm), hkdf.deriveKeyHex(ikm, salt, info, 42));
    }

    @Test
    void rfc5869TestCase2Sha256LongerInputsAndOutputs() {
        byte[] ikm = HEX.parseHex(
                "000102030405060708090a0b0c0d0e0f"
                        + "101112131415161718191a1b1c1d1e1f"
                        + "202122232425262728292a2b2c2d2e2f"
                        + "303132333435363738393a3b3c3d3e3f"
                        + "404142434445464748494a4b4c4d4e4f");
        byte[] salt = HEX.parseHex(
                "606162636465666768696a6b6c6d6e6f"
                        + "707172737475767778797a7b7c7d7e7f"
                        + "808182838485868788898a8b8c8d8e8f"
                        + "909192939495969798999a9b9c9d9e9f"
                        + "a0a1a2a3a4a5a6a7a8a9aaabacadaeaf");
        byte[] info = HEX.parseHex(
                "b0b1b2b3b4b5b6b7b8b9babbbcbdbebf"
                        + "c0c1c2c3c4c5c6c7c8c9cacbcccdcecf"
                        + "d0d1d2d3d4d5d6d7d8d9dadbdcdddedf"
                        + "e0e1e2e3e4e5e6e7e8e9eaebecedeeef"
                        + "f0f1f2f3f4f5f6f7f8f9fafbfcfdfeff");

        Hkdf hkdf = Hkdf.sha256();
        byte[] prk = hkdf.extract(salt, ikm);
        byte[] okm = hkdf.expand(prk, info, 82);

        assertEquals(
                "06a6b88c5853361a06104c9ceb35b45cef760014904671014a193f40c15fc244",
                HEX.formatHex(prk));
        assertEquals(
                "b11e398dc80327a1c8e7f78c596a49344f012eda2d4efad8a050cc4c19afa97c"
                        + "59045a99cac7827271cb41c65e590e09da3275600c2f09b8367793a9aca3db71"
                        + "cc30c58179ec3e87c14c01d5c1f3434f1d87",
                HEX.formatHex(okm));
    }

    @Test
    void rfc5869TestCase3Sha256NullAndEmptySaltAndInfo() {
        byte[] ikm = HEX.parseHex("0b0b0b0b0b0b0b0b0b0b0b0b0b0b0b0b0b0b0b0b0b0b");
        Hkdf hkdf = Hkdf.sha256();

        byte[] prkNull = hkdf.extract(null, ikm);
        byte[] prkEmpty = hkdf.extract(new byte[0], ikm);
        assertArrayEquals(prkNull, prkEmpty);
        assertEquals(
                "19ef24a32c717b167f33a91d6f648bdf96596776afdb6377ac434c1c293ccb04",
                HEX.formatHex(prkNull));

        byte[] okm = hkdf.expand(prkNull, null, 42);
        assertEquals(
                "8da4e775a563c18f715f802a063c5a31b8a11f5c5ee1879ec3454e5f3c738d2d9d201395faa4b61a96c8",
                HEX.formatHex(okm));
    }

    @Test
    void hkdfSha512SupportsDomainSeparationAndLargeOutput() {
        byte[] ikm = "master-secret-material".getBytes(StandardCharsets.UTF_8);
        byte[] salt = "tenant-salt-2026".getBytes(StandardCharsets.UTF_8);

        Hkdf hkdf = Hkdf.sha512();
        byte[] prk = hkdf.extract(salt, ikm);
        assertEquals(64, prk.length);

        byte[] encKey = hkdf.expand(prk, "aes-256-gcm".getBytes(StandardCharsets.UTF_8), 32);
        byte[] macKey = hkdf.expand(prk, "hmac-signing".getBytes(StandardCharsets.UTF_8), 64);
        byte[] encKeyAgain = hkdf.deriveKey(ikm, salt, "aes-256-gcm".getBytes(StandardCharsets.UTF_8), 32);

        assertEquals(32, encKey.length);
        assertEquals(64, macKey.length);
        assertArrayEquals(encKey, encKeyAgain);
        assertNotEquals(HEX.formatHex(encKey), HEX.formatHex(macKey).substring(0, 64));
    }

    @Test
    void rejectsInvalidLengthsAndNullInputs() {
        Hkdf sha256 = Hkdf.sha256();
        byte[] prk = sha256.extract(null, new byte[]{1, 2, 3});

        assertEquals(0, sha256.expand(prk, null, 0).length);
        assertThrows(NullPointerException.class, () -> sha256.extract(null, null));
        assertThrows(IllegalArgumentException.class, () -> sha256.expand(null, null, 16));
        assertThrows(IllegalArgumentException.class, () -> sha256.expand(new byte[0], null, 16));
        assertThrows(IllegalArgumentException.class, () -> sha256.expand(prk, null, -1));
        assertThrows(IllegalArgumentException.class, () -> sha256.expand(prk, null, 255 * 32 + 1));
    }
}
