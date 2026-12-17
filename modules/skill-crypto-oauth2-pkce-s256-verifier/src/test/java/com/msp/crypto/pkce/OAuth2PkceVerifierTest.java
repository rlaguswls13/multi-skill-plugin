package com.msp.crypto.pkce;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class OAuth2PkceVerifierTest {

    @Test
    void matchesRfc7636AppendixBTestVector() {
        String verifier = "dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk";
        String expected = "E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM";
        assertEquals(expected, OAuth2PkceVerifier.computeS256Challenge(verifier));
        assertTrue(OAuth2PkceVerifier.verify(verifier, expected, OAuth2PkceVerifier.Method.S256));
    }

    @Test
    void generatesAndVerifiesFreshPkcePair() {
        var pair = OAuth2PkceVerifier.generateS256();
        assertTrue(OAuth2PkceVerifier.isValidVerifierSyntax(pair.codeVerifier()));
        assertTrue(OAuth2PkceVerifier.verify(pair.codeVerifier(), pair.codeChallenge(), OAuth2PkceVerifier.Method.S256));
        assertFalse(OAuth2PkceVerifier.verify(pair.codeVerifier(), "wrong", OAuth2PkceVerifier.Method.S256));
    }

    @Test
    void rejectsShortVerifier() {
        assertFalse(OAuth2PkceVerifier.isValidVerifierSyntax("too-short"));
        assertThrows(IllegalArgumentException.class, () -> OAuth2PkceVerifier.computeS256Challenge("short"));
    }
}
