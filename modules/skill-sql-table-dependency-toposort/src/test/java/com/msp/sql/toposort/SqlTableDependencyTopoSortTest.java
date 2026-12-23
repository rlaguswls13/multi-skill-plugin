package com.msp.sql.toposort;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SqlTableDependencyTopoSortTest {

    @Test
    void ordersParentsBeforeChildrenForCreateAndReverseForDrop() {
        var sorter = new SqlTableDependencyTopoSort()
                .addForeignKey("order_items", "orders")
                .addForeignKey("orders", "users")
                .addForeignKey("order_items", "products");

        var create = sorter.createOrder();
        assertTrue(create.indexOf("users") < create.indexOf("orders"));
        assertTrue(create.indexOf("orders") < create.indexOf("order_items"));
        assertTrue(create.indexOf("products") < create.indexOf("order_items"));

        var drop = sorter.dropOrTruncateOrder();
        assertEquals("order_items", drop.get(0));
    }

    @Test
    void allowsSelfReferencingFk() {
        var sorter = new SqlTableDependencyTopoSort().addForeignKey("categories", "categories");
        assertEquals(List.of("categories"), sorter.createOrder());
    }

    @Test
    void detectsCircularDependency() {
        var sorter = new SqlTableDependencyTopoSort()
                .addForeignKey("a", "b")
                .addForeignKey("b", "a");
        assertThrows(IllegalStateException.class, sorter::createOrder);
    }
}
