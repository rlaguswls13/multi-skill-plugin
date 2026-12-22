package com.msp.crypto.sivtoken;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

class DeterministicSivTokenTest {

    private final DeterministicSivToken engine = new DeterministicSivToken(
            "0123456789abcdef0123456789abcdef".getBytes(StandardCharsets.UTF_8));

    @Test
    void producesDeterministicTokensForSameInputAndContext() {
        String t1 = engine.tokenize("alice@example.com", "users.email");
        String t2 = engine.tokenize("alice@example.com", "users.email");
        String tOtherCtx = engine.tokenize("alice@example.com", "leads.email");

        assertEquals(t1, t2);
        assertNotEquals(t1, tOtherCtx);
        assertEquals("alice@example.com", engine.detokenize(t1, "users.email"));
    }

    @Test
    void rejectsWrongContextOrTamperedToken() {
        String token = engine.tokenize("900101-1234567", "users.ssn");
        assertThrows(IllegalArgumentException.class, () -> engine.detokenize(token, "wrong.ctx"));

        char flipped = token.charAt(0) == 'A' ? 'B' : 'A';
        String tampered = flipped + token.substring(1);
        assertThrows(IllegalArgumentException.class, () -> engine.detokenize(tampered, "users.ssn"));
    }

    @Test
    void rejectsShortMasterKeyAndSupportsEmptyString() {
        assertThrows(IllegalArgumentException.class, () -> new DeterministicSivToken(new byte[16]));
        String emptyTok = engine.tokenize("", "ctx");
        assertEquals("", engine.detokenize(emptyTok, "ctx"));
    }
}
