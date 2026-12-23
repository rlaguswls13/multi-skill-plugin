package com.msp.val.ldapescape;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class LdapFilterDnEscaperTest {

    @Test
    void escapesRfc4515FilterInjectionPayload() {
        String escaped = LdapFilterDnEscaper.escapeFilterValue("admin)(|(uid=*))\\");
        assertEquals("admin\\29\\28|\\28uid=\\2a\\29\\29\\5c", escaped);
    }

    @Test
    void escapesRfc4514DnSpecialCharsAndEdgeSpaces() {
        String escaped = LdapFilterDnEscaper.escapeDnValue(" #Smith, Jr. + <admin> ");
        assertEquals("\\ #Smith\\, Jr. \\+ \\<admin\\>\\ ", escaped);
    }

    @Test
    void escapesNulByteInBothModes() {
        assertEquals("a\\00b", LdapFilterDnEscaper.escapeFilterValue("a\0b"));
        assertEquals("a\\00b", LdapFilterDnEscaper.escapeDnValue("a\0b"));
    }
}
