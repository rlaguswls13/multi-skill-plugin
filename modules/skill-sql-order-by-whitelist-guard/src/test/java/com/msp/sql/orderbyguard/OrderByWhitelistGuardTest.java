package com.msp.sql.orderbyguard;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class OrderByWhitelistGuardTest {

    @Test
    void buildsSafeOrderByWithAliasesAndNullsPlacement() {
        OrderByWhitelistGuard guard = OrderByWhitelistGuard.builder()
                .allow("createdAt", "o.created_at")
                .allow("amount", "o.total_amount")
                .allow("id", "o.id")
                .build();

        String clause = guard.buildClause(
                SortSpec.of("createdAt", SortDirection.DESC, NullsOrder.NULLS_LAST),
                SortSpec.asc("id")
        );

        assertEquals("ORDER BY o.created_at DESC NULLS LAST, o.id ASC", clause);
        assertTrue(guard.isAllowed("createdAt"));
        assertFalse(guard.isAllowed("password_hash"));
    }

    @Test
    void parsesApiSortExpressionsSafely() {
        OrderByWhitelistGuard guard = OrderByWhitelistGuard.builder()
                .allow("createdAt", "u.created_at")
                .allow("name", "u.display_name")
                .allow("score", "u.score")
                .build();

        assertEquals(
                "ORDER BY u.created_at DESC, u.display_name ASC",
                guard.parseAndBuild("-createdAt, +name"));

        assertEquals(
                "ORDER BY u.score DESC, u.display_name ASC",
                guard.parseAndBuild("score:desc, name:asc"));

        assertEquals(
                "ORDER BY u.score DESC NULLS LAST, u.display_name ASC NULLS FIRST",
                guard.parseAndBuild("score DESC NULLS LAST, name ASC NULLS FIRST"));
    }

    @Test
    void usesDefaultOrderWhenInputEmpty() {
        OrderByWhitelistGuard guardWithDefault = OrderByWhitelistGuard.builder()
                .allow("id")
                .allow("created_at")
                .defaultOrder(SortSpec.desc("created_at"), SortSpec.asc("id"))
                .build();

        assertEquals("ORDER BY created_at DESC, id ASC", guardWithDefault.buildClause(List.of()));
        assertEquals("ORDER BY created_at DESC, id ASC", guardWithDefault.parseAndBuild("   "));

        OrderByWhitelistGuard guardNoDefault = OrderByWhitelistGuard.builder()
                .allow("id")
                .build();
        assertEquals("", guardNoDefault.buildClause(List.of()));
    }

    @Test
    void rejectsSqlInjectionAttemptsInSortExpression() {
        OrderByWhitelistGuard guard = OrderByWhitelistGuard.builder()
                .allow("id", "u.id")
                .allow("name", "u.name")
                .build();

        assertThrows(IllegalArgumentException.class,
                () -> guard.parseAndBuild("id; DROP TABLE users--"));
        assertThrows(IllegalArgumentException.class,
                () -> guard.parseAndBuild("name DESC, (SELECT 1 FROM pg_shadow)"));
        assertThrows(IllegalArgumentException.class,
                () -> guard.parseAndBuild("CASE WHEN (1=1) THEN id ELSE name END"));
        assertThrows(IllegalArgumentException.class,
                () -> guard.buildClause(SortSpec.asc("id; --")));
        assertThrows(IllegalArgumentException.class,
                () -> guard.parseAndBuild("id ASC NULLS SIDEWAYS"));
    }

    @Test
    void rejectsUnsafePhysicalColumnInBuilderAndExcessiveSortFields() {
        assertThrows(IllegalArgumentException.class,
                () -> OrderByWhitelistGuard.builder().allow("bad", "id; DROP TABLE x"));

        OrderByWhitelistGuard limited = OrderByWhitelistGuard.builder()
                .allowAll(List.of("a", "b", "c"))
                .maxSortFields(2)
                .build();

        assertThrows(IllegalArgumentException.class,
                () -> limited.buildClause(SortSpec.asc("a"), SortSpec.asc("b"), SortSpec.asc("c")));
    }
}
