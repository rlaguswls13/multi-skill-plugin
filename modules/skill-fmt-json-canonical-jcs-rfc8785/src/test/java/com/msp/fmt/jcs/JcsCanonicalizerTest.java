package com.msp.fmt.jcs;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class JcsCanonicalizerTest {

    @Test
    void sortsObjectKeysByUtf16CodeUnitsPerRfc8785Section323() {
        Map<String, Object> input = new LinkedHashMap<>();
        input.put("\r", "Carriage Return");
        input.put("1", "One");
        input.put("\u0080", "Control");
        input.put("\uD83D\uDE00", "Emoji: Grinning Face"); // U+1F600 -> UTF-16 0xD83D 0xDE00
        input.put("\u00f6", "Latin Small Letter O With Diaeresis");
        input.put("\uFB33", "Hebrew Letter Dalet With Dagesh");
        input.put("</script>", "Browser Challenge");

        String canonical = JcsCanonicalizer.canonicalize(input);

        // RFC 8785 Section 3.2.3 order: \r (0x000D) < "1" (0x0031) < "</script>" (0x003C)
        // < \u0080 < \u00f6 < \uD83D\uDE00 (0xD83D) < \uFB33 (0xFB33)
        String expected = "{\"\\r\":\"Carriage Return\",\"1\":\"One\",\"</script>\":\"Browser Challenge\","
                + "\"\u0080\":\"Control\",\"\u00f6\":\"Latin Small Letter O With Diaeresis\","
                + "\"\uD83D\uDE00\":\"Emoji: Grinning Face\",\"\uFB33\":\"Hebrew Letter Dalet With Dagesh\"}";
        assertEquals(expected, canonical);
    }

    @Test
    void formatsNumbersPerRfc8785AppendixBVectors() {
        assertEquals("0", JcsCanonicalizer.canonicalize(0.0));
        assertEquals("0", JcsCanonicalizer.canonicalize(-0.0));
        assertEquals("100000000000000000000", JcsCanonicalizer.canonicalize(1e20));
        assertEquals("1e+21", JcsCanonicalizer.canonicalize(1e21));
        assertEquals("0.000001", JcsCanonicalizer.canonicalize(0.000001));
        assertEquals("1e-7", JcsCanonicalizer.canonicalize(0.0000001));
        assertEquals("333333333.3333333", JcsCanonicalizer.canonicalize(333333333.33333329));
        assertEquals("1e+30", JcsCanonicalizer.canonicalize(1E30));
        assertEquals("4.5", JcsCanonicalizer.canonicalize(4.50));
        assertEquals("0.002", JcsCanonicalizer.canonicalize(2e-3));
        assertEquals("1e-27", JcsCanonicalizer.canonicalize(1e-27));
    }

    @Test
    void escapesStringsCanonicallyWithLowercaseControlHex() {
        assertEquals("\"\\b\\t\\n\\f\\r\\\"\\\\/\\u0000\\u001f\"",
                JcsCanonicalizer.canonicalize("\b\t\n\f\r\"\\/\u0000\u001F"));
    }

    @Test
    void producesIdenticalBytesRegardlessOfInputKeyOrder() {
        List<Object> arr = Arrays.asList(true, null, "ok");
        Map<String, Object> m1 = new LinkedHashMap<>();
        m1.put("z", 1);
        m1.put("a", arr);

        Map<String, Object> m2 = new LinkedHashMap<>();
        m2.put("a", arr);
        m2.put("z", 1);

        assertEquals("{\"a\":[true,null,\"ok\"],\"z\":1}", JcsCanonicalizer.canonicalize(m1));
        assertArrayEquals(
                JcsCanonicalizer.canonicalizeUtf8(m1),
                JcsCanonicalizer.canonicalizeUtf8(m2));
        assertArrayEquals(
                "{\"a\":[true,null,\"ok\"],\"z\":1}".getBytes(StandardCharsets.UTF_8),
                JcsCanonicalizer.canonicalizeUtf8(m1));
    }

    @Test
    void rejectsNonFiniteNumbersAndNonStringKeys() {
        assertThrows(IllegalArgumentException.class, () -> JcsCanonicalizer.canonicalize(Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> JcsCanonicalizer.canonicalize(Double.POSITIVE_INFINITY));
        assertThrows(IllegalArgumentException.class, () -> JcsCanonicalizer.canonicalize(Double.NEGATIVE_INFINITY));
        assertThrows(IllegalArgumentException.class, () -> JcsCanonicalizer.canonicalize(Map.of(123, "bad")));
    }
}
