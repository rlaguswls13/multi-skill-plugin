package com.msp.val.homoglyph;

import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class ProfanityHomoglyphShieldTest {

    @Test
    void detectsLeetspeakPunctuationAndRepeatedCharObfuscation() {
        var shield = new ProfanityHomoglyphShield(Set.of("spam", "badword"));
        assertTrue(shield.containsBlockedTerm("$p.@.m!!!"));
        assertTrue(shield.containsBlockedTerm("b444d-w000rd"));
        assertFalse(shield.containsBlockedTerm("friendly hello message"));
    }

    @Test
    void detectsCyrillicHomoglyphSubstitution() {
        var shield = new ProfanityHomoglyphShield(Set.of("casino"));
        // Cyrillic 'а' (\u0430) and 'о' (\u043E)
        assertTrue(shield.containsBlockedTerm("c\u0430sin\u043E"));
    }

    @Test
    void handlesNullOrEmptyText() {
        var shield = new ProfanityHomoglyphShield(Set.of("spam"));
        assertFalse(shield.containsBlockedTerm(null));
        assertTrue(shield.findMatches("").isEmpty());
    }
}
