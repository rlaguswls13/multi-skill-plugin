package com.msp.fmt.cssstyle;

import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class CssInlineStyleParserTest {

    @Test
    void parsesAndNormalizesPropertyNames() {
        Map<String, String> map = CssInlineStyleParser.parse("Color: #333; FONT-SIZE: 14px; color: red;");
        assertEquals("red", map.get("color"));
        assertEquals("14px", map.get("font-size"));
    }

    @Test
    void stripsDisallowedPropertiesAndUnsafeExpressions() {
        String raw = "color: blue; background: url(javascript:alert(1)); width: expression(1+1); font-weight: bold";
        String clean = CssInlineStyleParser.sanitize(raw, Set.of("color", "background", "width", "font-weight"));
        assertEquals("color: blue; font-weight: bold", clean);
    }

    @Test
    void detectsUnsafeCssValues() {
        assertTrue(CssInlineStyleParser.isUnsafeValue("url(http://evil.example/x.png)"));
        assertTrue(CssInlineStyleParser.isUnsafeValue("expr ession(1)".replace(" ", "")));
        assertFalse(CssInlineStyleParser.isUnsafeValue("1px solid #ccc"));
    }
}
