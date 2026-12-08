package com.msp.sql.likeescape;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SqlLikeWildcardEscaperTest {

    @Test
    void escapesAllWildcardsAndEscapeCharWithDefaultBackslash() {
        String escaped = SqlLikeWildcardEscaper.escape("50%_off [VIP]\\deal");
        assertEquals("50\\%\\_off \\[VIP]\\\\deal", escaped);
    }

    @Test
    void buildsStartsWithEndsWithContainsAndExactPatterns() {
        LikePattern starts = SqlLikeWildcardEscaper.startsWith("admin_");
        assertEquals("admin\\_%".replace("\\\\", "\\"), starts.pattern());
        assertEquals("admin\\_%", starts.pattern());
        assertEquals("ESCAPE '\\'", starts.escapeClause());
        assertEquals("u.username LIKE ? ESCAPE '\\'", starts.toSqlPredicate("u.username"));

        LikePattern ends = SqlLikeWildcardEscaper.endsWith("100%");
        assertEquals("%100\\%", ends.pattern());

        LikePattern contains = SqlLikeWildcardEscaper.contains("a_b%c");
        assertEquals("%a\\_b\\%c%", contains.pattern());

        LikePattern exact = SqlLikeWildcardEscaper.exact("[test]");
        assertEquals("\\[test]", exact.pattern());
    }

    @Test
    void supportsCustomEscapeCharAndOptionalBracketEscaping() {
        LikePattern custom = SqlLikeWildcardEscaper.contains("100%!_item[1]", '!');
        assertEquals("%100!%!!!_item![1]%", custom.pattern());
        assertEquals("ESCAPE '!'", custom.escapeClause());
        assertEquals("p.title LIKE ? ESCAPE '!'", custom.toSqlPredicate("p.title"));

        String noBracketEscape = SqlLikeWildcardEscaper.escape("tag[0]_100%", '!', false);
        assertEquals("tag[0]!_100!%", noBracketEscape);
    }

    @Test
    void handlesEmptyInputAndPlainTextWithoutWildcards() {
        assertEquals("", SqlLikeWildcardEscaper.escape(""));
        assertEquals("hello world", SqlLikeWildcardEscaper.escape("hello world"));
        assertEquals("%%", SqlLikeWildcardEscaper.contains("").pattern());
    }

    @Test
    void rejectsInvalidEscapeCharsNullInputAndUnsafeColumnIdentifiers() {
        assertThrows(NullPointerException.class, () -> SqlLikeWildcardEscaper.escape(null));
        assertThrows(IllegalArgumentException.class, () -> SqlLikeWildcardEscaper.escape("abc", '%'));
        assertThrows(IllegalArgumentException.class, () -> SqlLikeWildcardEscaper.escape("abc", '_'));
        assertThrows(IllegalArgumentException.class, () -> SqlLikeWildcardEscaper.escape("abc", '\''));
        assertThrows(IllegalArgumentException.class, () -> SqlLikeWildcardEscaper.escape("abc", ' '));

        LikePattern p = SqlLikeWildcardEscaper.contains("test");
        assertThrows(IllegalArgumentException.class, () -> p.toSqlPredicate("name; DROP TABLE users--"));
    }
}
