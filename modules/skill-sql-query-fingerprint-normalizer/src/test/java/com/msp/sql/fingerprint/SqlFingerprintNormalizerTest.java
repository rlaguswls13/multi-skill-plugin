package com.msp.sql.fingerprint;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SqlFingerprintNormalizerTest {

    @Test
    void stripsCommentsCollapsesWhitespaceAndReplacesLiterals() {
        String raw = """
                /* trace_id=98765 */
                SELECT  u.id, u.email -- fetch user
                FROM    users u
                WHERE   u.email = 'alice@example.com'
                  AND   u.age >= 25
                  AND   u.balance = -120.50;
                """;

        String normalized = SqlFingerprintNormalizer.normalize(raw);
        assertEquals(
                "select u.id, u.email from users u where u.email = ? and u.age >= ? and u.balance = ?",
                normalized);
    }

    @Test
    void foldsInListsIntoCanonicalPlaceholder() {
        String q1 = "SELECT * FROM orders WHERE status IN ('PAID', 'SHIPPED', 'DELIVERED') AND id IN (101, 102)";
        String q2 = "select * from orders where status in ('PENDING') and id in (999, 1000, 1001, 1002)";

        SqlFingerprint fp1 = SqlFingerprintNormalizer.fingerprint(q1);
        SqlFingerprint fp2 = SqlFingerprintNormalizer.fingerprint(q2);

        assertEquals("select * from orders where status in (?+) and id in (?+)", fp1.normalizedSql());
        assertEquals(fp1.normalizedSql(), fp2.normalizedSql());
        assertEquals(fp1.sha256Id(), fp2.sha256Id());
        assertEquals(64, fp1.sha256Id().length());
        assertEquals(16, fp1.shortId().length());
    }

    @Test
    void preservesDigitsInIdentifiersAndEscapedQuotesInStrings() {
        String sql = "SELECT col1, user_2 FROM table3 WHERE bio = 'O''Reilly -- not a comment /* nope */' AND flag = 0x1A2F";
        String normalized = SqlFingerprintNormalizer.normalize(sql);

        assertEquals("select col1, user_2 from table3 where bio = ? and flag = ?", normalized);
    }

    @Test
    void handlesScientificNotationAndMysqlHashComments() {
        String sql = "SELECT price FROM products # mysql comment\nWHERE weight > 1.5e-3 AND qty = 42";
        String normalized = SqlFingerprintNormalizer.normalize(sql);

        assertEquals("select price from products where weight > ? and qty = ?", normalized);
    }

    @Test
    void rejectsNullBlankOrCommentOnlyInput() {
        assertThrows(IllegalArgumentException.class, () -> SqlFingerprintNormalizer.normalize(null));
        assertThrows(IllegalArgumentException.class, () -> SqlFingerprintNormalizer.normalize("   \n\t "));
        assertThrows(IllegalArgumentException.class, () -> SqlFingerprintNormalizer.normalize("/* only comment */ -- line"));
    }
}
