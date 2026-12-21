package com.msp.test.sqlcount;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SqlQueryCountAsserterTest {

    @Test
    void classifiesAndCountsQueriesByVerb() {
        var asserter = new SqlQueryCountAsserter();
        asserter.record("SELECT * FROM orders");
        asserter.record("INSERT INTO audit VALUES (1)");
        asserter.record("UPDATE orders SET status='PAID'");
        asserter.record("DELETE FROM tmp");

        assertEquals(4, asserter.totalCount());
        assertEquals(1, asserter.countOf(SqlQueryCountAsserter.Verb.SELECT));
        assertDoesNotThrow(() -> asserter.assertMaxTotal(4));
        assertDoesNotThrow(() -> asserter.assertMaxSelects(1));
    }

    @Test
    void failsAssertionOnNPlusOneSelectExplosion() {
        var asserter = new SqlQueryCountAsserter();
        for (int i = 0; i < 11; i++) asserter.record("select id from items where id=" + i);
        AssertionError err = assertThrows(AssertionError.class, () -> asserter.assertMaxSelects(2));
        assertTrue(err.getMessage().contains("N+1"));
    }

    @Test
    void resetsRecordedCountsCleanly() {
        var asserter = new SqlQueryCountAsserter();
        asserter.record("SELECT 1");
        asserter.reset();
        assertEquals(0, asserter.totalCount());
    }
}
