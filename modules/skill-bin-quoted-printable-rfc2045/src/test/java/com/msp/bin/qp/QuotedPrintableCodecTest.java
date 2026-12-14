package com.msp.bin.qp;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class QuotedPrintableCodecTest {

    @Test
    void roundTripsKoreanUtf8AndEqualsSign() {
        String text = "안녕하세요 = Hello!";
        String enc = QuotedPrintableCodec.encodeUtf8(text);
        assertTrue(enc.contains("=3D"));
        assertEquals(text, QuotedPrintableCodec.decodeUtf8(enc));
    }

    @Test
    void insertsSoftLineBreaksAt76Chars() {
        String longText = "a".repeat(160);
        String enc = QuotedPrintableCodec.encodeUtf8(longText);
        assertTrue(enc.contains("=\r\n"));
        for (String line : enc.split("\r\n")) {
            assertTrue(line.length() <= 76, "Line exceeded 76 chars: " + line.length());
        }
        assertEquals(longText, QuotedPrintableCodec.decodeUtf8(enc));
    }

    @Test
    void encodesTrailingWhitespaceSafely() {
        String enc = QuotedPrintableCodec.encodeUtf8("hello ");
        assertTrue(enc.endsWith("=20"));
        assertEquals("hello ", QuotedPrintableCodec.decodeUtf8(enc));
    }

    @Test
    void decodesSoftLineBreaksWithLfAndCrLf() {
        assertEquals("HelloWorld", QuotedPrintableCodec.decodeUtf8("Hello=\r\nWorld"));
        assertEquals("HelloWorld", QuotedPrintableCodec.decodeUtf8("Hello=\nWorld"));
    }

    @Test
    void rejectsMalformedHexEscapes() {
        assertThrows(IllegalArgumentException.class, () -> QuotedPrintableCodec.decode("=ZZ"));
        assertThrows(IllegalArgumentException.class, () -> QuotedPrintableCodec.decode("abc=1"));
    }
}
