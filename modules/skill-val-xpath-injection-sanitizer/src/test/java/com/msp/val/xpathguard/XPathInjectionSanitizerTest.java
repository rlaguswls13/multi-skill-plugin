package com.msp.val.xpathguard;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class XPathInjectionSanitizerTest {

    @Test
    void quotesPlainAndSingleQuotedLiterals() {
        assertEquals("'alice'", XPathInjectionSanitizer.quoteLiteral("alice"));
        assertEquals("\"O'Brien\"", XPathInjectionSanitizer.quoteLiteral("O'Brien"));
    }

    @Test
    void buildsConcatForMixedQuotes() {
        assertEquals("concat('a', \"'\", 'b\"c')", XPathInjectionSanitizer.quoteLiteral("a'b\"c"));
    }

    @Test
    void detectsCommonXPathInjectionPayloads() {
        assertTrue(XPathInjectionSanitizer.isSuspicious("' or '1'='1"));
        assertTrue(XPathInjectionSanitizer.isSuspicious("admin'] | //user['"));
        assertFalse(XPathInjectionSanitizer.isSuspicious("normal_user"));
    }
}
