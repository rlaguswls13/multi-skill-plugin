package com.msp.dsl.namedprintf;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class NamedPrintfFormatterTest {

    @Test
    void formatsNamedStringFloatAndPaddedIntegerSpecifiers() {
        String out = NamedPrintfFormatter.format(
                "Order %(id)04d for %(user)s: $%(total).2f (100%%)",
                Map.of("id", 7, "user", "Kim", "total", 19.5));
        assertEquals("Order 0007 for Kim: $19.50 (100%)", out);
    }

    @Test
    void supportsReusingSameNamedKeyMultipleTimes() {
        String out = NamedPrintfFormatter.format("%(x)s-%(x)s", Map.of("x", "ok"));
        assertEquals("ok-ok", out);
    }

    @Test
    void rejectsMissingNamedKey() {
        assertThrows(IllegalArgumentException.class, () -> NamedPrintfFormatter.format("Hi %(name)s", Map.of()));
    }
}
