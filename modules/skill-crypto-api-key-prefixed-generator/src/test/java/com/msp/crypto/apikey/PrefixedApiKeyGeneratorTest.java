package com.msp.crypto.apikey;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class PrefixedApiKeyGeneratorTest {

    @Test
    void generatesAndParsesMultiSegmentPrefixedKey() {
        String key = PrefixedApiKeyGenerator.generate("sk_live");

        Optional<ParsedApiKey> parsedOpt = PrefixedApiKeyGenerator.parse(key);
        assertTrue(parsedOpt.isPresent());

        ParsedApiKey parsed = parsedOpt.get();
        assertEquals("sk_live", parsed.prefix());
        assertEquals(32, parsed.payload().length());
        assertEquals(8, parsed.checksum().length());
        assertTrue(PrefixedApiKeyGenerator.verify(key));
    }

    @Test
    void supportsBothSha256TruncatedAndCrc32Checksums() {
        String shaKey = PrefixedApiKeyGenerator.generate("pk_test", 24, ChecksumAlgorithm.SHA256_TRUNCATED);
        String crcKey = PrefixedApiKeyGenerator.generate("rk_prod", 24, ChecksumAlgorithm.CRC32);

        assertTrue(PrefixedApiKeyGenerator.verify(shaKey, ChecksumAlgorithm.SHA256_TRUNCATED));
        assertTrue(PrefixedApiKeyGenerator.verify(crcKey, ChecksumAlgorithm.CRC32));
        // Cross-algorithm verification should fail
        assertFalse(PrefixedApiKeyGenerator.verify(shaKey, ChecksumAlgorithm.CRC32));
        assertFalse(PrefixedApiKeyGenerator.verify(crcKey, ChecksumAlgorithm.SHA256_TRUNCATED));
    }

    @Test
    void detectsSingleCharacterTamperingInPrefixPayloadOrChecksum() {
        String key = PrefixedApiKeyGenerator.generate("sk_live");
        assertTrue(PrefixedApiKeyGenerator.verify(key));

        // Tamper prefix
        String badPrefix = "pk_live" + key.substring("sk_live".length());
        assertFalse(PrefixedApiKeyGenerator.verify(badPrefix));

        // Tamper payload character
        int payloadStart = "sk_live_".length();
        char flippedPayloadChar = key.charAt(payloadStart) == 'A' ? 'B' : 'A';
        String badPayload = key.substring(0, payloadStart) + flippedPayloadChar + key.substring(payloadStart + 1);
        assertFalse(PrefixedApiKeyGenerator.verify(badPayload));

        // Tamper checksum last char
        char last = key.charAt(key.length() - 1);
        char flippedHex = last == '0' ? '1' : '0';
        String badChecksum = key.substring(0, key.length() - 1) + flippedHex;
        ApiKeyValidationResult res = PrefixedApiKeyGenerator.validate(
                badChecksum, "sk_live", ChecksumAlgorithm.SHA256_TRUNCATED);
        assertFalse(res.valid());
        assertEquals("INVALID_CHECKSUM", res.reason());
    }

    @Test
    void enforcesExpectedPrefixDuringValidation() {
        String testKey = PrefixedApiKeyGenerator.generate("pk_test");
        ApiKeyValidationResult mismatch = PrefixedApiKeyGenerator.validate(
                testKey, "sk_live", ChecksumAlgorithm.SHA256_TRUNCATED);
        assertFalse(mismatch.valid());
        assertEquals("pk_test", mismatch.prefix());
        assertEquals("PREFIX_MISMATCH", mismatch.reason());

        ApiKeyValidationResult match = PrefixedApiKeyGenerator.validate(
                testKey, "pk_test", ChecksumAlgorithm.SHA256_TRUNCATED);
        assertTrue(match.valid());
        assertEquals("OK", match.reason());
    }

    @Test
    void generatesUniqueHighEntropyKeys() {
        Set<String> keys = new HashSet<>();
        for (int i = 0; i < 100; i++) {
            String key = PrefixedApiKeyGenerator.generate("sk_live");
            assertTrue(keys.add(key), "Duplicate API key generated");
        }
        assertEquals(100, keys.size());
    }

    @Test
    void rejectsInvalidPrefixLengthsAndMalformedStrings() {
        assertThrows(IllegalArgumentException.class, () -> PrefixedApiKeyGenerator.generate(null));
        assertThrows(IllegalArgumentException.class, () -> PrefixedApiKeyGenerator.generate("SK_LIVE"));
        assertThrows(IllegalArgumentException.class, () -> PrefixedApiKeyGenerator.generate("sk_live_"));
        assertThrows(IllegalArgumentException.class,
                () -> PrefixedApiKeyGenerator.generate("sk_live", 8, ChecksumAlgorithm.SHA256_TRUNCATED));

        assertTrue(PrefixedApiKeyGenerator.parse(null).isEmpty());
        assertTrue(PrefixedApiKeyGenerator.parse("not_a_key").isEmpty());
        assertFalse(PrefixedApiKeyGenerator.verify("sk_live_short_12345678"));
    }
}
