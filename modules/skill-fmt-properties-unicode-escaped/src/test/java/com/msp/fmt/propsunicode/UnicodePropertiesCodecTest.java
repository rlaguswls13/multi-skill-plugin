package com.msp.fmt.propsunicode;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class UnicodePropertiesCodecTest {

    @Test
    void encodesAndDecodesKoreanUnicodeEscapes() {
        Map<String, String> input = new LinkedHashMap<>();
        input.put("greeting", "안녕하세요");
        input.put("line", "a\nb");

        String encoded = UnicodePropertiesCodec.encode(input, true);
        assertTrue(encoded.contains("\\uc548\\ub155"));
        assertTrue(encoded.contains("a\\nb"));

        Map<String, String> decoded = UnicodePropertiesCodec.decode(encoded);
        assertEquals("안녕하세요", decoded.get("greeting"));
        assertEquals("a\nb", decoded.get("line"));
    }

    @Test
    void preservesInsertionOrder() {
        Map<String, String> input = new LinkedHashMap<>();
        input.put("z.key", "1");
        input.put("a.key", "2");
        input.put("m.key", "3");
        Map<String, String> decoded = UnicodePropertiesCodec.decode(UnicodePropertiesCodec.encode(input, false));
        assertEquals(List.of("z.key", "a.key", "m.key"), List.copyOf(decoded.keySet()));
    }

    @Test
    void skipsCommentsAndSupportsColonSeparator() {
        String raw = """
                # comment
                ! another comment
                host: localhost
                port = 8080
                """;
        Map<String, String> decoded = UnicodePropertiesCodec.decode(raw);
        assertEquals("localhost", decoded.get("host"));
        assertEquals("8080", decoded.get("port"));
    }

    @Test
    void escapesKeyDelimitersAndLeadingValueSpace() {
        Map<String, String> input = Map.of("k=1", " lead");
        String encoded = UnicodePropertiesCodec.encode(input, true);
        assertEquals(" lead", UnicodePropertiesCodec.decode(encoded).get("k=1"));
    }

    @Test
    void rejectsIncompleteUnicodeEscape() {
        assertThrows(IllegalArgumentException.class, () -> UnicodePropertiesCodec.unescape("\\u12"));
    }
}
