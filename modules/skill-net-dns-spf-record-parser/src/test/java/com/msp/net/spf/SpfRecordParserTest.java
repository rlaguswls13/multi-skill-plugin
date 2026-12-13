package com.msp.net.spf;

import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class SpfRecordParserTest {

    @Test
    void parsesValidEnterpriseSpfRecordAndCountsDnsLookups() {
        String txt = "v=spf1 ip4:192.0.2.0/24 ip6:2001:db8::/32 a:mail.example.com/24//64 mx include:_spf.google.com ~all";
        SpfRecord record = SpfRecordParser.parse(txt);

        assertTrue(record.isValid());
        assertEquals("v=spf1", record.version());
        assertEquals(6, record.mechanisms().size());
        // a + mx + include = 3 DNS lookups (ip4, ip6, all do NOT count)
        assertEquals(3, record.dnsLookupCount());
        assertFalse(record.exceedsDnsLookupLimit());
        assertEquals(Optional.of(SpfQualifier.SOFTFAIL), record.allQualifier());

        SpfMechanism aMech = record.mechanisms().get(2);
        assertEquals(SpfMechanismType.A, aMech.type());
        assertEquals("mail.example.com", aMech.value());
        assertEquals(24, aMech.ipv4Cidr());
        assertEquals(64, aMech.ipv6Cidr());
    }

    @Test
    void flagsErrorWhenDnsLookupCountExceedsTen() {
        StringBuilder sb = new StringBuilder("v=spf1");
        for (int i = 1; i <= 10; i++) {
            sb.append(" include:s").append(i).append(".example.com");
        }
        sb.append(" mx -all"); // 11 DNS lookups -> violates RFC 7208 §4.6.4

        SpfRecord record = SpfRecordParser.parse(sb.toString());

        assertFalse(record.isValid());
        assertEquals(11, record.dnsLookupCount());
        assertTrue(record.exceedsDnsLookupLimit());
        assertTrue(record.validation().errors().stream().anyMatch(e -> e.contains("exceeds RFC 7208 limit")));
    }

    @Test
    void extractsModifiersAndReportsWarningsForPtrAndRedirectWithAll() {
        String txt = "v=spf1 ptr:example.com redirect=_spf.corp.example.com exp=explain.example.com -all ip4:10.0.0.1";
        SpfRecord record = SpfRecordParser.parse(txt);

        assertTrue(record.isValid());
        assertEquals(Optional.of("_spf.corp.example.com"), record.redirectTarget());
        assertEquals(Optional.of("explain.example.com"), record.explanationDomain());
        // ptr (1) + redirect (1) = 2 lookups
        assertEquals(2, record.dnsLookupCount());
        assertTrue(record.validation().warnings().stream().anyMatch(w -> w.contains("Deprecated 'ptr'")));
        assertTrue(record.validation().warnings().stream().anyMatch(w -> w.contains("Unreachable mechanism")));
        assertTrue(record.validation().warnings().stream().anyMatch(w -> w.contains("'redirect' modifier is ignored")));
    }

    @Test
    void expandsRfc7208MacrosWithReversalTruncationAndEscapes() {
        SpfMacroContext ctx = SpfMacroContext.of("alice@sub.example.com", "192.0.2.55", "mail.sender.net");

        assertEquals("55.2.0.192.in-addr.example.com",
                SpfRecordParser.expandMacro("%{ir}.%{v}.%{d2}", ctx));
        assertEquals("alice.sub.example.com",
                SpfRecordParser.expandMacro("%{l}.%{o}", ctx));
        assertEquals("100% ok%20mail.sender.net",
                SpfRecordParser.expandMacro("100%%%_ok%-%{h}", ctx));
        assertEquals("alice%40sub.example.com",
                SpfRecordParser.expandMacro("%{S}", ctx));
    }

    @Test
    void rejectsInvalidVersionBadIp4DuplicateModifierAndUnknownMechanism() {
        SpfRecord badVer = SpfRecordParser.parse("v=spf2 include:a.com -all");
        assertFalse(badVer.isValid());

        SpfRecord badIp = SpfRecordParser.parse("v=spf1 ip4:999.1.1.1/33 -all");
        assertFalse(badIp.isValid());

        SpfRecord dupRedirect = SpfRecordParser.parse("v=spf1 redirect=a.com redirect=b.com");
        assertFalse(dupRedirect.isValid());
        assertTrue(dupRedirect.validation().errors().stream().anyMatch(e -> e.contains("Duplicate SPF modifier")));

        SpfRecord unknownMech = SpfRecordParser.parse("v=spf1 bogus:foo.com -all");
        assertFalse(unknownMech.isValid());

        SpfRecord blank = SpfRecordParser.parse("   ");
        assertFalse(blank.isValid());
    }
}
