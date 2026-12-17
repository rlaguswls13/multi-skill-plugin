package com.msp.crypto.saml;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SamlAssertionXmlParserTest {

    private static final String SAMPLE_ASSERTION = """
            <saml:Assertion xmlns:saml="urn:oasis:names:tc:SAML:2.0:assertion" ID="_abc123" Version="2.0">
              <saml:Issuer>https://idp.example.com</saml:Issuer>
              <saml:Subject>
                <saml:NameID>alice@example.com</saml:NameID>
              </saml:Subject>
              <saml:Conditions NotBefore="2026-01-01T00:00:00Z" NotOnOrAfter="2026-01-01T01:00:00Z">
                <saml:AudienceRestriction>
                  <saml:Audience>https://sp.example.com</saml:Audience>
                </saml:AudienceRestriction>
              </saml:Conditions>
              <saml:AttributeStatement>
                <saml:Attribute Name="role">
                  <saml:AttributeValue>admin</saml:AttributeValue>
                  <saml:AttributeValue>editor</saml:AttributeValue>
                </saml:Attribute>
              </saml:AttributeStatement>
            </saml:Assertion>
            """;

    @Test
    void parsesCoreClaimsAndAttributes() {
        var assertion = SamlAssertionXmlParser.parse(SAMPLE_ASSERTION);
        assertEquals("_abc123", assertion.id());
        assertEquals("https://idp.example.com", assertion.issuer());
        assertEquals("alice@example.com", assertion.nameId());
        assertEquals(List.of("https://sp.example.com"), assertion.audiences());
        assertEquals(List.of("admin", "editor"), assertion.attributes().get("role"));
    }

    @Test
    void validatesTimeWindowAndAudience() {
        var assertion = SamlAssertionXmlParser.parse(SAMPLE_ASSERTION);
        assertTrue(assertion.isValidAt(Instant.parse("2026-01-01T00:30:00Z"), "https://sp.example.com"));
        assertFalse(assertion.isValidAt(Instant.parse("2026-01-01T01:00:00Z"), "https://sp.example.com"));
        assertFalse(assertion.isValidAt(Instant.parse("2026-01-01T00:30:00Z"), "https://wrong.example.com"));
    }

    @Test
    void rejectsXxeDoctypePayload() {
        String xxe = """
                <?xml version="1.0"?>
                <!DOCTYPE foo [ <!ENTITY xxe SYSTEM "file:///etc/passwd"> ]>
                <Assertion ID="_1"><Issuer>&xxe;</Issuer></Assertion>
                """;
        assertThrows(IllegalArgumentException.class, () -> SamlAssertionXmlParser.parse(xxe));
    }
}
