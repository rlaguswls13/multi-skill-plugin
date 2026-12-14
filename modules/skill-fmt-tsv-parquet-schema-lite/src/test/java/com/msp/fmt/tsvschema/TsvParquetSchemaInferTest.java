package com.msp.fmt.tsvschema;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TsvParquetSchemaInferTest {

    @Test
    void infersColumnTypesAndNullabilityFromTsv() {
        String tsv = "id\tscore\tactive\tnote\n1\t98.5\ttrue\thello\n2\t100\tfalse\t\n";
        var schema = TsvParquetSchemaInfer.infer(tsv);
        assertEquals(4, schema.size());
        assertEquals(TsvParquetSchemaInfer.ColumnType.INT64, schema.get(0).type());
        assertFalse(schema.get(0).nullable());
        assertEquals(TsvParquetSchemaInfer.ColumnType.DOUBLE, schema.get(1).type());
        assertEquals(TsvParquetSchemaInfer.ColumnType.BOOLEAN, schema.get(2).type());
        assertEquals(TsvParquetSchemaInfer.ColumnType.UTF8, schema.get(3).type());
        assertTrue(schema.get(3).nullable());
    }

    @Test
    void formatsParquetMessageDdl() {
        var schema = TsvParquetSchemaInfer.infer("id\tname\n1\talice\n");
        String ddl = TsvParquetSchemaInfer.toParquetMessageDdl("users", schema);
        assertTrue(ddl.contains("required int64 id;"));
        assertTrue(ddl.contains("required binary (UTF8) name;"));
    }

    @Test
    void handlesEmptyInput() {
        assertTrue(TsvParquetSchemaInfer.infer("").isEmpty());
    }
}
