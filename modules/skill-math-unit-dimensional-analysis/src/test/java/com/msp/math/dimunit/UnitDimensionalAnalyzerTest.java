package com.msp.math.dimunit;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class UnitDimensionalAnalyzerTest {

    @Test
    void computesForceFromMassAndAcceleration() {
        var m = new UnitDimensionalAnalyzer.Quantity(10.0, UnitDimensionalAnalyzer.Dimension.MASS);
        var a = new UnitDimensionalAnalyzer.Quantity(9.8, UnitDimensionalAnalyzer.Dimension.ACCELERATION);
        var f = m.multiply(a);
        assertEquals(UnitDimensionalAnalyzer.Dimension.FORCE, f.dimension());
        assertEquals(98.0, f.siValue(), 1e-9);
    }

    @Test
    void dividesLengthByTimeToVelocity() {
        var d = new UnitDimensionalAnalyzer.Quantity(100.0, UnitDimensionalAnalyzer.Dimension.LENGTH);
        var t = new UnitDimensionalAnalyzer.Quantity(10.0, UnitDimensionalAnalyzer.Dimension.TIME);
        var v = d.divide(t);
        assertEquals(UnitDimensionalAnalyzer.Dimension.VELOCITY, v.dimension());
        assertEquals(10.0, v.siValue(), 1e-9);
    }

    @Test
    void rejectsAddingIncompatibleDimensions() {
        var m = new UnitDimensionalAnalyzer.Quantity(1.0, UnitDimensionalAnalyzer.Dimension.MASS);
        var l = new UnitDimensionalAnalyzer.Quantity(1.0, UnitDimensionalAnalyzer.Dimension.LENGTH);
        assertThrows(IllegalArgumentException.class, () -> m.add(l));
    }
}
