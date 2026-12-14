package com.msp.dsl.cellrecalc;

import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class DependencyCellRecalculatorTest {

    @Test
    void cascadesRecalculationInTopologicalOrder() {
        var sheet = new DependencyCellRecalculator();
        sheet.setConstant("A1", 10);
        sheet.setFormula("B1", Set.of("A1"), m -> m.get("A1") * 2);
        sheet.setFormula("C1", Set.of("A1", "B1"), m -> m.get("A1") + m.get("B1"));

        assertEquals(30.0, sheet.valueOf("C1"), 1e-9);
        sheet.setConstant("A1", 50);
        assertEquals(100.0, sheet.valueOf("B1"), 1e-9);
        assertEquals(150.0, sheet.valueOf("C1"), 1e-9);
    }

    @Test
    void detectsAndBlocksCircularReferences() {
        var sheet = new DependencyCellRecalculator();
        sheet.setConstant("A1", 1);
        sheet.setFormula("B1", Set.of("A1"), m -> m.get("A1") + 1);
        assertThrows(IllegalStateException.class, () ->
                sheet.setFormula("A1", Set.of("B1"), m -> m.get("B1") + 1));
    }

    @Test
    void throwsOnUnknownCellQuery() {
        var sheet = new DependencyCellRecalculator();
        assertThrows(IllegalArgumentException.class, () -> sheet.valueOf("Z1"));
    }
}
