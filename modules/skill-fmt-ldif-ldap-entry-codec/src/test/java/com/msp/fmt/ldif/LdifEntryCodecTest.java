package com.msp.fmt.ldif;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class LdifEntryCodecTest {

    @Test
    void roundTripsAsciiAndUtf8Base64Entries() {
        var entry = new LdifEntryCodec.LdifEntry(
                "cn=kim,ou=users,dc=example,dc=com",
                Map.of("objectClass", List.of("person", "inetOrgPerson"), "displayName", List.of("김민수")));
        String encoded = LdifEntryCodec.encode(List.of(entry));
        assertTrue(encoded.contains("displayName:: "));
        var parsed = LdifEntryCodec.parse(encoded);
        assertEquals(1, parsed.size());
        assertEquals("김민수", parsed.get(0).attributes().get("displayName").get(0));
        assertEquals(List.of("person", "inetOrgPerson"), parsed.get(0).attributes().get("objectClass"));
    }

    @Test
    void unfoldsContinuedLinesAndIgnoresComments() {
        String raw = "# comment\nversion: 1\ndn: cn=alice,\n dc=example,dc=com\ncn: alice\n";
        var parsed = LdifEntryCodec.parse(raw);
        assertEquals(1, parsed.size());
        assertEquals("cn=alice,dc=example,dc=com", parsed.get(0).dn());
    }

    @Test
    void parsesMultipleEntriesSeparatedByBlankLine() {
        String raw = "dn: cn=a\ncn: a\n\ndn: cn=b\ncn: b\n";
        assertEquals(2, LdifEntryCodec.parse(raw).size());
    }
}
