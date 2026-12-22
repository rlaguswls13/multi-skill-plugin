package com.msp.ds.sparsetable;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class SparseTable2DTest {

    @Test
    void putsGetsAndSlicesRowsAndColumns() {
        var table = new SparseTable2D<String, String, Integer>();
        table.put("r1", "c1", 10);
        table.put("r1", "c2", 20);
        table.put("r2", "c1", 30);

        assertEquals(3, table.cellCount());
        assertEquals(20, table.get("r1", "c2"));
        assertEquals(Map.of("c1", 10, "c2", 20), table.row("r1"));
        assertEquals(Map.of("r1", 10, "r2", 30), table.column("c1"));
    }

    @Test
    void removesCellsAndPrunesEmptyRows() {
        var table = new SparseTable2D<String, String, String>();
        table.put("r1", "c1", "x");
        assertEquals("x", table.remove("r1", "c1"));
        assertEquals(0, table.cellCount());
        assertTrue(table.rowKeySet().isEmpty());
    }

    @Test
    void rejectsNullArguments() {
        var table = new SparseTable2D<String, String, String>();
        assertThrows(NullPointerException.class, () -> table.put(null, "c", "v"));
        assertThrows(NullPointerException.class, () -> table.put("r", "c", null));
    }
}
