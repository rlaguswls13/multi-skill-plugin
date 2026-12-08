package com.msp.net.punycode;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PunycodeCodecTest {

    @Test
    void encodesAndDecodesKoreanAndGermanIdnDomains() {
        assertEquals("xn--3e0b707e.kr", PunycodeCodec.toAscii("한국.kr"));
        assertEquals("한국.kr", PunycodeCodec.toUnicode("xn--3e0b707e.kr"));

        assertEquals("xn--mnchen-3ya.de", PunycodeCodec.toAscii("münchen.de"));
        assertEquals("münchen.de", PunycodeCodec.toUnicode("xn--mnchen-3ya.de"));
    }

    @Test
    void encodesMultiLabelAndIdeographicSeparatorDomains() {
        String ascii = PunycodeCodec.toAscii("서울\u3002한국\uFF0Ekr");
        assertEquals("xn--2i4bq6h.xn--3e0b707e.kr", ascii);
        assertEquals(java.net.IDN.toASCII("서울.한국.kr"), ascii);
        assertEquals("서울.한국.kr", PunycodeCodec.toUnicode(ascii));
    }

    @Test
    void matchesRfc3492OfficialTestVectors() {
        // RFC 3492 Section 7.1 (Sample strings)
        assertEquals("bcher-kva", PunycodeCodec.encode("bücher"));
        assertEquals("bücher", PunycodeCodec.decode("bcher-kva"));

        // Japanese: 3年B組金八先生 -> 3B-ww4c5e180e575a65lsy2b
        assertEquals("3B-ww4c5e180e575a65lsy2b", PunycodeCodec.encode("3年B組金八先生"));
        assertEquals("3年B組金八先生", PunycodeCodec.decode("3B-ww4c5e180e575a65lsy2b"));
    }

    @Test
    void preservesPureAsciiDomainsAndHandlesTrailingDot() {
        assertEquals("api.example.com", PunycodeCodec.toAscii("API.Example.COM"));
        assertEquals("api.example.com", PunycodeCodec.toUnicode("api.example.com"));
        assertEquals("xn--3e0b707e.kr.", PunycodeCodec.toAscii("한국.kr."));
        assertEquals("한국.kr.", PunycodeCodec.toUnicode("XN--3E0B707E.kr."));
    }

    @Test
    void roundTripsSupplementaryUnicodeEmojiCodePoints() {
        String emojiDomain = "☕🚀.example";
        String ascii = PunycodeCodec.toAscii(emojiDomain);
        assertTrue(ascii.startsWith("xn--") && ascii.endsWith(".example"));
        assertEquals(emojiDomain, PunycodeCodec.toUnicode(ascii));
    }

    @Test
    void rejectsMalformedPunycodeAndBlankDomains() {
        assertThrows(IllegalArgumentException.class, () -> PunycodeCodec.toAscii(null));
        assertThrows(IllegalArgumentException.class, () -> PunycodeCodec.toAscii("   "));
        assertThrows(IllegalArgumentException.class, () -> PunycodeCodec.toAscii("a..b.kr"));
        assertThrows(IllegalArgumentException.class, () -> PunycodeCodec.decode("invalid!char"));
        assertThrows(IllegalArgumentException.class, () -> PunycodeCodec.decode("9999999999"));
        assertThrows(IllegalArgumentException.class, () -> PunycodeCodec.decode("9"));
    }
}
