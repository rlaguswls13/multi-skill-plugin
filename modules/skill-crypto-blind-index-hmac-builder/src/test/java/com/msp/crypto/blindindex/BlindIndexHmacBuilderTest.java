package com.msp.crypto.blindindex;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class BlindIndexHmacBuilderTest {

    private final BlindIndexHmacBuilder builder = new BlindIndexHmacBuilder(
            "blind-index-master-key-123456".getBytes(StandardCharsets.UTF_8), 16);

    @Test
    void normalizesEmailAndPhoneAndSeparatesColumnDomains() {
        String e1 = builder.buildIndex("users.email", "  Alice+promo@Example.COM ", BlindIndexHmacBuilder.Normalizer.EMAIL_CANONICAL);
        String e2 = builder.buildIndex("users.email", "alice@example.com", BlindIndexHmacBuilder.Normalizer.EMAIL_CANONICAL);
        String eOtherCol = builder.buildIndex("admins.email", "alice@example.com", BlindIndexHmacBuilder.Normalizer.EMAIL_CANONICAL);

        assertEquals(32, e1.length());
        assertEquals(e1, e2);
        assertNotEquals(e1, eOtherCol);

        String p1 = builder.buildIndex("users.phone", "010-1234-5678", BlindIndexHmacBuilder.Normalizer.DIGITS_ONLY);
        String p2 = builder.buildIndex("users.phone", "01012345678", BlindIndexHmacBuilder.Normalizer.DIGITS_ONLY);
        assertEquals(p1, p2);
    }

    @Test
    void buildsPrefixBlindIndexesForStartsWithSearch() {
        List<String> prefixes = builder.buildPrefixIndexes(
                "users.name", "  Christopher ", BlindIndexHmacBuilder.Normalizer.LOWERCASE_TRIM, 2, 5);
        assertEquals(4, prefixes.size());

        List<String> query = builder.buildPrefixIndexes(
                "users.name", "chris", BlindIndexHmacBuilder.Normalizer.LOWERCASE_TRIM, 5, 5);
        assertTrue(prefixes.contains(query.get(0)));
    }

    @Test
    void validatesKeyAndOutputLengthConstraints() {
        assertThrows(IllegalArgumentException.class, () -> new BlindIndexHmacBuilder(new byte[8], 16));
        assertThrows(IllegalArgumentException.class, () -> new BlindIndexHmacBuilder(new byte[16], 2));
        assertThrows(IllegalArgumentException.class, () -> new BlindIndexHmacBuilder(new byte[16], 40));
    }
}
