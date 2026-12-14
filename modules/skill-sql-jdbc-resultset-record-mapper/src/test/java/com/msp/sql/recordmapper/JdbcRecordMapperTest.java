package com.msp.sql.recordmapper;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class JdbcRecordMapperTest {

    enum OrderStatus { PAID, CANCELLED }

    record OrderRow(long orderId, String customerName, BigDecimal totalAmount, boolean isPriority, OrderStatus status) {}

    @Test
    void mapsSnakeCaseColumnsToCamelCaseRecord() {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("order_id", 1001);
        row.put("customer_name", "Kim");
        row.put("total_amount", "49900.50");
        row.put("is_priority", 1);
        row.put("status", "PAID");

        OrderRow mapped = JdbcRecordMapper.mapRow(row, OrderRow.class);
        assertEquals(1001L, mapped.orderId());
        assertEquals("Kim", mapped.customerName());
        assertEquals(new BigDecimal("49900.50"), mapped.totalAmount());
        assertTrue(mapped.isPriority());
        assertEquals(OrderStatus.PAID, mapped.status());
    }

    @Test
    void appliesPrimitiveDefaultsForNullValues() {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("order_id", null);
        row.put("customer_name", null);
        row.put("is_priority", null);

        OrderRow mapped = JdbcRecordMapper.mapRow(row, OrderRow.class);
        assertEquals(0L, mapped.orderId());
        assertNull(mapped.customerName());
        assertFalse(mapped.isPriority());
    }

    @Test
    void matchesCaseInsensitivelyForUpperCaseDbColumns() {
        Map<String, Object> row = Map.of(
                "ORDER_ID", 77L,
                "CUSTOMER_NAME", "Lee",
                "TOTAL_AMOUNT", BigDecimal.TEN,
                "IS_PRIORITY", true,
                "STATUS", "CANCELLED"
        );
        OrderRow mapped = JdbcRecordMapper.mapRow(row, OrderRow.class);
        assertEquals(77L, mapped.orderId());
        assertEquals(OrderStatus.CANCELLED, mapped.status());
    }

    @Test
    void convertsNumericTypesSafely() {
        record Metrics(int count, double ratio) {}
        Metrics m = JdbcRecordMapper.mapRow(Map.of("count", 5L, "ratio", "0.75"), Metrics.class);
        assertEquals(5, m.count());
        assertEquals(0.75, m.ratio(), 1e-9);
    }

    @Test
    void rejectsUnsupportedConversion() {
        record Bad(java.time.Instant ts) {}
        assertThrows(IllegalArgumentException.class, () ->
                JdbcRecordMapper.mapRow(Map.of("ts", "not-an-instant-obj"), Bad.class));
    }
}
