package com.msp.net.emailsyntax;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class EmailSyntaxValidatorTest {

    @Test
    void acceptsStandardAndPlusAddressedEmails() {
        var res = EmailSyntaxValidator.validate("alice.kim+alerts@Example.CO.KR");
        assertTrue(res.valid());
        assertEquals("alice.kim+alerts", res.localPart());
        assertEquals("example.co.kr", res.domain());
        assertFalse(res.disposable());
    }

    @Test
    void detectsDisposableEmailDomains() {
        var res = EmailSyntaxValidator.validate("bot123@mailinator.com");
        assertTrue(res.valid());
        assertTrue(res.disposable());
    }

    @Test
    void rejectsDoubleDotsLeadingDotsAndMissingTld() {
        assertFalse(EmailSyntaxValidator.validate(".lead@example.com").valid());
        assertFalse(EmailSyntaxValidator.validate("a..b@example.com").valid());
        assertFalse(EmailSyntaxValidator.validate("user@localhost").valid());
        assertFalse(EmailSyntaxValidator.validate("user@a.b").valid());
    }

    @Test
    void enforcesRfc5321LengthLimits() {
        String longLocal = "a".repeat(65) + "@example.com";
        assertFalse(EmailSyntaxValidator.validate(longLocal).valid());
        assertFalse(EmailSyntaxValidator.validate("").valid());
    }

    @Test
    void sortsMxRecordsByAscendingPreference() {
        List<EmailSyntaxValidator.MxRecord> sorted = EmailSyntaxValidator.sortMxByPreference(List.of(
                new EmailSyntaxValidator.MxRecord(30, "mx3.example.com"),
                new EmailSyntaxValidator.MxRecord(10, "mx1.example.com"),
                new EmailSyntaxValidator.MxRecord(20, "mx2.example.com")
        ));
        assertEquals("mx1.example.com", sorted.get(0).exchange());
        assertEquals("mx3.example.com", sorted.get(2).exchange());
    }
}
