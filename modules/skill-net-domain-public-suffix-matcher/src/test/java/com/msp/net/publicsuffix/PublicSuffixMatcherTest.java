package com.msp.net.publicsuffix;

import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class PublicSuffixMatcherTest {

    @Test
    void extractsMultiLevelCcTldsAndSubdomains() {
        DomainParts kr = PublicSuffixMatcher.parseDomain("api.v2.naver.co.kr");
        assertEquals("co.kr", kr.publicSuffix());
        assertEquals("naver.co.kr", kr.registrableDomain());
        assertEquals("api.v2", kr.subdomain());
        assertFalse(kr.isPublicSuffixOnly());

        DomainParts uk = PublicSuffixMatcher.parseDomain("WWW.BBC.CO.UK.");
        assertEquals("www.bbc.co.uk", uk.normalizedDomain());
        assertEquals("co.uk", uk.publicSuffix());
        assertEquals("bbc.co.uk", uk.registrableDomain());
        assertEquals("www", uk.subdomain());

        assertEquals(Optional.of("example.com.au"),
                PublicSuffixMatcher.extractRegistrableDomain("shop.example.com.au"));
        assertEquals(Optional.of("sony.co.jp"),
                PublicSuffixMatcher.extractRegistrableDomain("docs.sony.co.jp"));
    }

    @Test
    void extractsStandardSingleLevelTlds() {
        DomainParts parts = PublicSuffixMatcher.parseDomain("sub.example.com");
        assertEquals("com", parts.publicSuffix());
        assertEquals("example.com", parts.registrableDomain());
        assertEquals("sub", parts.subdomain());

        DomainParts apex = PublicSuffixMatcher.parseDomain("example.org");
        assertEquals("org", apex.publicSuffix());
        assertEquals("example.org", apex.registrableDomain());
        assertEquals("", apex.subdomain());
        assertTrue(apex.subdomainOptional().isEmpty());
    }

    @Test
    void handlesPublicSuffixOnlyInputs() {
        DomainParts parts = PublicSuffixMatcher.parseDomain("co.kr");
        assertTrue(parts.isPublicSuffixOnly());
        assertEquals("co.kr", parts.publicSuffix());
        assertNull(parts.registrableDomain());
        assertTrue(PublicSuffixMatcher.defaultMatcher().isPublicSuffix("or.kr"));
        assertFalse(PublicSuffixMatcher.defaultMatcher().isPublicSuffix("kisa.or.kr"));
    }

    @Test
    void handlesWildcardAndExceptionRules() {
        // *.ck makes foo.ck a public suffix, so bar.foo.ck has registrable domain bar.foo.ck
        DomainParts wildcardMatch = PublicSuffixMatcher.parseDomain("a.b.foo.ck");
        assertEquals("foo.ck", wildcardMatch.publicSuffix());
        assertEquals("b.foo.ck", wildcardMatch.registrableDomain());
        assertEquals("a", wildcardMatch.subdomain());

        // !www.ck overrides *.ck so public suffix is "ck" and registrable domain is "www.ck"
        DomainParts exceptionMatch = PublicSuffixMatcher.parseDomain("sub.www.ck");
        assertEquals("ck", exceptionMatch.publicSuffix());
        assertEquals("www.ck", exceptionMatch.registrableDomain());
        assertEquals("sub", exceptionMatch.subdomain());
    }

    @Test
    void supportsCustomPrivateSuffixRegistration() {
        PublicSuffixMatcher custom = PublicSuffixMatcher.builder()
                .addRule("github.io")
                .addRule("s3.ap-northeast-2.amazonaws.com")
                .build();

        DomainParts gh = custom.parse("docs.alice.github.io");
        assertEquals("github.io", gh.publicSuffix());
        assertEquals("alice.github.io", gh.registrableDomain());
        assertEquals("docs", gh.subdomain());

        assertEquals(Optional.of("my-bucket.s3.ap-northeast-2.amazonaws.com"),
                custom.registrableDomain("my-bucket.s3.ap-northeast-2.amazonaws.com"));
    }

    @Test
    void rejectsMalformedDomains() {
        assertThrows(IllegalArgumentException.class, () -> PublicSuffixMatcher.parseDomain(null));
        assertThrows(IllegalArgumentException.class, () -> PublicSuffixMatcher.parseDomain("   "));
        assertThrows(IllegalArgumentException.class, () -> PublicSuffixMatcher.parseDomain(".example.com"));
        assertThrows(IllegalArgumentException.class, () -> PublicSuffixMatcher.parseDomain("a..b.com"));
        assertThrows(IllegalArgumentException.class, () -> PublicSuffixMatcher.parseDomain("-bad.com"));
        assertThrows(IllegalArgumentException.class, () -> PublicSuffixMatcher.parseDomain("bad host.com"));
    }
}
