package com.msp.fmt.securitytxt;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SecurityTxtCodecTest {

    @Test
    void parsesAndQueriesCaseInsensitively() {
        String raw = "# Security contact\nContact: mailto:sec@example.com\ncontact: https://example.com/sec\nExpires: 2027-01-01T00:00:00Z\n";
        var doc = SecurityTxtCodec.parse(raw);
        assertEquals(2, doc.values("CONTACT").size());
        assertEquals("mailto:sec@example.com", doc.first("contact").orElseThrow());
        assertTrue(SecurityTxtCodec.validateSecurityTxt(doc).isEmpty());
    }

    @Test
    void validatesMissingRfc9116Fields() {
        var doc = SecurityTxtCodec.parse("Contact: sec@example.com\n");
        var errs = SecurityTxtCodec.validateSecurityTxt(doc);
        assertEquals(2, errs.size());
        assertFalse(errs.isEmpty());
    }

    @Test
    void formatsAndParsesRobotsTxtRoundTrip() {
        var entries = List.of(
                new SecurityTxtCodec.Entry("User-agent", "*"),
                new SecurityTxtCodec.Entry("Disallow", "/admin"));
        String out = SecurityTxtCodec.format(entries);
        var reparsed = SecurityTxtCodec.parse(out);
        assertEquals("/admin", reparsed.first("Disallow").orElseThrow());
    }
}
