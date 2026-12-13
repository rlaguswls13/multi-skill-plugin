package com.msp.dsl.sqltpl;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class SqlTemplateEngineTest {

    @Test
    void buildsDynamicWhereStrippingLeadingAndOrAndOmittingWhenEmpty() {
        String tpl = """
                SELECT id, name, price FROM products
                <where>
                  <if test="category != null and category != ''">
                    AND category = #{category}
                  </if>
                  <if test="maxPrice != null">
                    AND price <= #{maxPrice}
                  </if>
                </where>
                ORDER BY id
                """;

        BoundSql both = SqlTemplateEngine.bindDefault(tpl, Map.of("category", "BOOKS", "maxPrice", 30000));
        assertEquals("SELECT id, name, price FROM products WHERE category = ? AND price <= ? ORDER BY id", both.sql());
        assertEquals(List.of("BOOKS", 30000), both.parameters());

        BoundSql secondOnly = SqlTemplateEngine.bindDefault(tpl, Map.of("maxPrice", 15000));
        assertEquals("SELECT id, name, price FROM products WHERE price <= ? ORDER BY id", secondOnly.sql());
        assertEquals(List.of(15000), secondOnly.parameters());

        BoundSql none = SqlTemplateEngine.bindDefault(tpl, Map.of());
        assertEquals("SELECT id, name, price FROM products ORDER BY id", none.sql());
        assertTrue(none.parameters().isEmpty());
    }

    @Test
    void buildsDynamicUpdateSetStrippingTrailingComma() {
        String tpl = """
                UPDATE users
                <set>
                  <if test="name != null">name = #{name},</if>
                  <if test="email != null">email = #{email},</if>
                </set>
                WHERE id = #{id}
                """;

        BoundSql bound = SqlTemplateEngine.bindDefault(tpl, Map.of("name", "Alice", "id", 42L));
        assertEquals("UPDATE users SET name = ? WHERE id = ?", bound.sql());
        assertEquals(List.of("Alice", 42L), bound.parameters());
    }

    @Test
    void expandsForeachInClauseWithOrderedBindParameters() {
        String tpl = """
                SELECT * FROM orders
                <where>
                  <if test="status != null">status = #{status}</if>
                  <if test="ids != null">
                    AND id IN <foreach collection="ids" item="id" open="(" separator=", " close=")">#{id}</foreach>
                  </if>
                </where>
                """;

        BoundSql bound = SqlTemplateEngine.bindDefault(tpl, Map.of(
                "status", "PAID",
                "ids", List.of(101, 102, 103)
        ));
        assertEquals("SELECT * FROM orders WHERE status = ? AND id IN (?, ?, ?)", bound.sql());
        assertEquals(List.of("PAID", 101, 102, 103), bound.parameters());
    }

    @Test
    void preventsSqlInjectionByKeepingUserInputInBindParameters() {
        String tpl = "SELECT * FROM users <where><if test=\"user.name != null\">AND name = #{user.name}</if></where>";
        String malicious = "admin' OR '1'='1";
        BoundSql bound = SqlTemplateEngine.bindDefault(tpl, Map.of("user", Map.of("name", malicious)));

        assertEquals("SELECT * FROM users WHERE name = ?", bound.sql());
        assertFalse(bound.sql().contains("OR '1'='1"));
        assertEquals(List.of(malicious), bound.parameters());
    }

    @Test
    void preservesNullBindValuesAndHandlesEmptyForeachSafely() {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("note", null);
        params.put("id", 7);

        BoundSql bound = SqlTemplateEngine.bindDefault("UPDATE tasks SET note = #{note} WHERE id = #{id}", params);
        assertEquals("UPDATE tasks SET note = ? WHERE id = ?", bound.sql());
        assertEquals(2, bound.parameters().size());
        assertNull(bound.parameters().get(0));
        assertEquals(7, bound.parameters().get(1));

        BoundSql emptyIn = SqlTemplateEngine.bindDefault(
                "SELECT 1 <foreach collection=\"ids\" item=\"x\" open=\"(\" separator=\",\" close=\")\">#{x}</foreach>",
                Map.of("ids", List.of())
        );
        assertEquals("SELECT 1", emptyIn.sql());
    }

    @Test
    void rejectsMalformedOrUnclosedSqlTemplateTags() {
        assertThrows(SqlTemplateException.class, () -> SqlTemplateEngine.bindDefault("SELECT * FROM t <if test=\"a != null\">WHERE a = 1", Map.of()));
        assertThrows(SqlTemplateException.class, () -> SqlTemplateEngine.bindDefault("SELECT * FROM t <where>a = 1</set>", Map.of()));
        assertThrows(SqlTemplateException.class, () -> SqlTemplateEngine.bindDefault("SELECT * FROM t <if>a = 1</if>", Map.of()));
    }
}
