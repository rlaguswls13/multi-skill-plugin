package com.msp.sql.ddldiff;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SqlDdlDiffGeneratorTest {

    @Test
    void generatesPostgresAlterStatementsForColumnAddDropAndModify() {
        TableSnapshot before = TableSnapshot.builder("users")
                .column(ColumnSpec.primaryKey("id", "BIGINT"))
                .column(ColumnSpec.of("email", "VARCHAR(100)"))
                .column(ColumnSpec.withDefault("legacy_flag", "BOOLEAN", false, "false"))
                .build();

        TableSnapshot after = TableSnapshot.builder("users")
                .column(ColumnSpec.primaryKey("id", "BIGINT"))
                .column(ColumnSpec.withDefault("email", "VARCHAR(255)", false, "'unknown@example.com'"))
                .column(ColumnSpec.withDefault("created_at", "TIMESTAMP", false, "CURRENT_TIMESTAMP"))
                .build();

        MigrationPlan plan = SqlDdlDiffGenerator.diffTable(before, after, DdlDialect.POSTGRES);

        assertFalse(plan.isEmpty());
        assertTrue(plan.hasDestructiveChanges());
        assertEquals(List.of(
                "ALTER TABLE \"users\" ALTER COLUMN \"email\" TYPE VARCHAR(255);",
                "ALTER TABLE \"users\" ALTER COLUMN \"email\" SET NOT NULL;",
                "ALTER TABLE \"users\" ALTER COLUMN \"email\" SET DEFAULT 'unknown@example.com';",
                "ALTER TABLE \"users\" ADD COLUMN \"created_at\" TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP;",
                "ALTER TABLE \"users\" DROP COLUMN \"legacy_flag\";"
        ), plan.statements());
    }

    @Test
    void generatesMysqlModifyColumnAndIndexDdl() {
        TableSnapshot before = TableSnapshot.builder("orders")
                .column(ColumnSpec.primaryKey("id", "BIGINT"))
                .column(ColumnSpec.of("status", "VARCHAR(20)"))
                .index(IndexSpec.of("idx_orders_old", List.of("status")))
                .build();

        TableSnapshot after = TableSnapshot.builder("orders")
                .column(ColumnSpec.primaryKey("id", "BIGINT"))
                .column(ColumnSpec.withDefault("status", "VARCHAR(40)", false, "'PENDING'"))
                .index(IndexSpec.unique("idx_orders_status", List.of("status", "id")))
                .build();

        MigrationPlan plan = SqlDdlDiffGenerator.diffTable(before, after, DdlDialect.MYSQL);

        assertEquals(List.of(
                "DROP INDEX `idx_orders_old` ON `orders`;",
                "ALTER TABLE `orders` MODIFY COLUMN `status` VARCHAR(40) NOT NULL DEFAULT 'PENDING';",
                "CREATE UNIQUE INDEX `idx_orders_status` ON `orders` (`status`, `id`);"
        ), plan.statements());
    }

    @Test
    void diffsConstraintsAcrossBothDialects() {
        TableSnapshot before = TableSnapshot.builder("order_items")
                .column(ColumnSpec.primaryKey("id", "BIGINT"))
                .column(ColumnSpec.notNull("order_id", "BIGINT"))
                .column(ColumnSpec.notNull("qty", "INT"))
                .constraint(ConstraintSpec.foreignKey("fk_old_order", List.of("order_id"), "orders", List.of("id")))
                .build();

        TableSnapshot after = TableSnapshot.builder("order_items")
                .column(ColumnSpec.primaryKey("id", "BIGINT"))
                .column(ColumnSpec.notNull("order_id", "BIGINT"))
                .column(ColumnSpec.notNull("qty", "INT"))
                .constraint(ConstraintSpec.foreignKey("fk_order_items_order", List.of("order_id"), "orders", List.of("id")))
                .constraint(ConstraintSpec.check("chk_qty_positive", "qty > 0"))
                .build();

        MigrationPlan mysqlPlan = SqlDdlDiffGenerator.diffTable(before, after, DdlDialect.MYSQL);
        assertEquals(List.of(
                "ALTER TABLE `order_items` DROP FOREIGN KEY `fk_old_order`;",
                "ALTER TABLE `order_items` ADD CONSTRAINT `fk_order_items_order` FOREIGN KEY (`order_id`) REFERENCES `orders` (`id`);",
                "ALTER TABLE `order_items` ADD CONSTRAINT `chk_qty_positive` CHECK (qty > 0);"
        ), mysqlPlan.statements());

        MigrationPlan pgPlan = SqlDdlDiffGenerator.diffTable(before, after, DdlDialect.POSTGRES);
        assertTrue(pgPlan.statements().get(0).equals("ALTER TABLE \"order_items\" DROP CONSTRAINT \"fk_old_order\";"));
    }

    @Test
    void diffsEntireSchemaIncludingCreateAndDropTables() {
        TableSnapshot users = TableSnapshot.builder("users")
                .column(ColumnSpec.primaryKey("id", "BIGINT"))
                .build();
        TableSnapshot legacy = TableSnapshot.builder("legacy_logs")
                .column(ColumnSpec.primaryKey("id", "BIGINT"))
                .build();
        TableSnapshot sessions = TableSnapshot.builder("sessions")
                .column(ColumnSpec.primaryKey("id", "BIGINT"))
                .column(ColumnSpec.notNull("user_id", "BIGINT"))
                .index(IndexSpec.of("idx_sessions_user", List.of("user_id")))
                .build();

        MigrationPlan plan = SqlDdlDiffGenerator.diffSchema(
                SchemaSnapshot.of(users, legacy),
                SchemaSnapshot.of(users, sessions),
                DdlDialect.POSTGRES
        );

        assertEquals(List.of(
                "CREATE TABLE \"sessions\" (\"id\" BIGINT NOT NULL, \"user_id\" BIGINT NOT NULL, PRIMARY KEY (\"id\"));",
                "CREATE INDEX \"idx_sessions_user\" ON \"sessions\" (\"user_id\");",
                "DROP TABLE \"legacy_logs\";"
        ), plan.statements());
    }

    @Test
    void returnsEmptyPlanWhenSnapshotsAreIdenticalAndRejectsMismatchedTableNames() {
        TableSnapshot v1 = TableSnapshot.builder("products")
                .column(ColumnSpec.primaryKey("id", "BIGINT"))
                .column(ColumnSpec.notNull("sku", "varchar(64)"))
                .build();
        TableSnapshot v2 = TableSnapshot.builder("products")
                .column(ColumnSpec.primaryKey("id", "bigint"))
                .column(ColumnSpec.notNull("sku", "VARCHAR(64)"))
                .build();

        MigrationPlan empty = SqlDdlDiffGenerator.diffTable(v1, v2, DdlDialect.POSTGRES);
        assertTrue(empty.isEmpty());
        assertFalse(empty.hasDestructiveChanges());
        assertEquals("", empty.toSqlScript());

        TableSnapshot other = TableSnapshot.builder("customers")
                .column(ColumnSpec.primaryKey("id", "BIGINT"))
                .build();
        assertThrows(IllegalArgumentException.class,
                () -> SqlDdlDiffGenerator.diffTable(v1, other, DdlDialect.POSTGRES));
    }
}
