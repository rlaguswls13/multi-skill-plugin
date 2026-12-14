package com.msp.dsl.icuformat;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class IcuMessageFormatterLiteTest {

    @Test
    void formatsPluralBranchesWithHashSubstitution() {
        String tpl = "You have {count, plural, =0 {no messages} one {# message} other {# messages}}.";
        assertEquals("You have no messages.", IcuMessageFormatterLite.format(tpl, Map.of("count", 0)));
        assertEquals("You have 1 message.", IcuMessageFormatterLite.format(tpl, Map.of("count", 1)));
        assertEquals("You have 5 messages.", IcuMessageFormatterLite.format(tpl, Map.of("count", 5)));
    }

    @Test
    void formatsSelectBranchesAndNestedVariables() {
        String tpl = "{role, select, admin {Admin {name}} other {Guest {name}}}";
        assertEquals("Admin Kim", IcuMessageFormatterLite.format(tpl, Map.of("role", "admin", "name", "Kim")));
        assertEquals("Guest Lee", IcuMessageFormatterLite.format(tpl, Map.of("role", "viewer", "name", "Lee")));
    }

    @Test
    void rejectsUnclosedBrace() {
        assertThrows(IllegalArgumentException.class, () -> IcuMessageFormatterLite.format("Hello {name", Map.of()));
    }
}
