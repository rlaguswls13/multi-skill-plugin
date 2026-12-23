package com.msp.crypto.oidreg;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class Asn1OidRegistryResolverTest {

    @Test
    void resolvesOidToAlgorithmName() {
        assertEquals("Ed25519", Asn1OidRegistryResolver.resolveName("1.3.101.112").orElseThrow());
        assertEquals("SHA256withRSA", Asn1OidRegistryResolver.resolveName("1.2.840.113549.1.1.11").orElseThrow());
        assertEquals("AES-256-GCM", Asn1OidRegistryResolver.resolveName("2.16.840.1.101.3.4.1.46").orElseThrow());
    }

    @Test
    void resolvesNameToOidCaseInsensitively() {
        assertEquals("2.16.840.1.101.3.4.2.1", Asn1OidRegistryResolver.resolveOid("sha-256").orElseThrow());
        assertEquals("1.3.101.110", Asn1OidRegistryResolver.resolveOid("X25519").orElseThrow());
        assertTrue(Asn1OidRegistryResolver.resolveOid("UNKNOWN_ALG").isEmpty());
    }

    @Test
    void validatesDottedOidSyntax() {
        assertTrue(Asn1OidRegistryResolver.isValidOidSyntax("1.2.840.113549.1.1.1"));
        assertFalse(Asn1OidRegistryResolver.isValidOidSyntax("9.1.2"));
        assertFalse(Asn1OidRegistryResolver.isValidOidSyntax("1.2.abc"));
    }
}
