package com.msp.fmt.vcard;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class VCardRfc6350CodecTest {

    @Test
    void roundTripsVCard40() {
        var card = new VCardRfc6350Codec.VCard(
                "Kim, Minsoo", "MSP Corp", List.of("minsoo@example.com"), List.of("+82-10-1234-5678"), Map.of("TITLE", "Lead"));
        String encoded = VCardRfc6350Codec.encode(card);
        assertTrue(encoded.contains("VERSION:4.0"));
        assertEquals(card, VCardRfc6350Codec.decode(encoded));
    }

    @Test
    void unfoldsFoldedLinesAndParameterizedProperties() {
        String raw = "BEGIN:VCARD\r\nVERSION:4.0\r\nFN:Alice\r\n  Wonder\r\nEMAIL;TYPE=work:alice@ex.com\r\nEND:VCARD\r\n";
        var card = VCardRfc6350Codec.decode(raw);
        assertEquals("Alice Wonder", card.fullName());
        assertEquals(List.of("alice@ex.com"), card.emails());
    }

    @Test
    void rejectsVCardWithoutFullName() {
        assertThrows(IllegalArgumentException.class, () -> VCardRfc6350Codec.decode("BEGIN:VCARD\r\nEND:VCARD"));
    }
}
