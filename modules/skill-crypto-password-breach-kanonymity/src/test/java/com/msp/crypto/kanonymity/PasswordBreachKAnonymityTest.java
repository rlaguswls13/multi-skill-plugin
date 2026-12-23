package com.msp.crypto.kanonymity;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PasswordBreachKAnonymityTest {

    @Test
    void computesStandardSha1PrefixAndSuffix() {
        var q = PasswordBreachKAnonymity.prepareQuery("password");
        assertEquals("5BAA6", q.prefix5());
        assertEquals("1E4C9B93F3F0682250B6CF8331B7EE68FD8", q.suffix35());
    }

    @Test
    void detectsBreachedPasswordFromRangeResponse() {
        String body = """
                0018A45C4D1DEF81644B54AB7F969B88D65:1
                1E4C9B93F3F0682250B6CF8331B7EE68FD8:9545824
                1E4F2222222222222222222222222222222:12
                """;
        var res = PasswordBreachKAnonymity.matchRangeResponse("password", body);
        assertTrue(res.breached());
        assertEquals(9_545_824L, res.count());
        assertEquals("5BAA6", res.prefix5());
    }

    @Test
    void returnsNotBreachedWhenSuffixAbsentOrCountZero() {
        String body = "1E4C9B93F3F0682250B6CF8331B7EE68FD8:0\n";
        var res = PasswordBreachKAnonymity.matchRangeResponse("password", body);
        assertFalse(res.breached());
        assertEquals(0L, res.count());

        var clean = PasswordBreachKAnonymity.matchRangeResponse("unique-strong-99!#", body);
        assertFalse(clean.breached());
    }
}
