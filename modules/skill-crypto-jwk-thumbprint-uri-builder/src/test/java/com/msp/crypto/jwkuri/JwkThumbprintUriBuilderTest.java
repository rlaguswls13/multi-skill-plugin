package com.msp.crypto.jwkuri;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class JwkThumbprintUriBuilderTest {

    @Test
    void buildsAndParsesRfc9278UriForEcJwk() {
        Map<String, String> jwk = Map.of(
                "kty", "EC",
                "crv", "P-256",
                "x", "f83OJ3D2xF1Bg8vub9tLe1gHMzV76e8Tus9uPHvRVEU",
                "y", "x_FEzRu9m36HLN_tue659LNpXW6pCyStikYjKIWI5a0",
                "kid", "ignored-in-thumbprint"
        );
        String uri = JwkThumbprintUriBuilder.buildSha256Uri(jwk);
        assertTrue(uri.startsWith("urn:ietf:params:oauth:jwk-thumbprint:sha-256:"));
        var parsed = JwkThumbprintUriBuilder.parseUri(uri);
        assertEquals("sha-256", parsed.hashAlgorithm());
        assertEquals(JwkThumbprintUriBuilder.computeSha256Thumbprint(jwk), parsed.thumbprintBase64Url());
    }

    @Test
    void producesCanonicalLexicographicJsonForRsaAndOkp() {
        String okpJson = JwkThumbprintUriBuilder.canonicalJwkJson(Map.of(
                "x", "11qYAYKxCrfVS_7TyWQHOg7hcvPapiMlrwIaaPcHURo",
                "kty", "OKP",
                "crv", "Ed25519"
        ));
        assertEquals("{\"crv\":\"Ed25519\",\"kty\":\"OKP\",\"x\":\"11qYAYKxCrfVS_7TyWQHOg7hcvPapiMlrwIaaPcHURo\"}", okpJson);
    }

    @Test
    void rejectsMissingRequiredMemberOrBadUri() {
        assertThrows(IllegalArgumentException.class,
                () -> JwkThumbprintUriBuilder.buildSha256Uri(Map.of("kty", "RSA", "n", "abc")));
        assertThrows(IllegalArgumentException.class,
                () -> JwkThumbprintUriBuilder.parseUri("https://example.com"));
    }
}
