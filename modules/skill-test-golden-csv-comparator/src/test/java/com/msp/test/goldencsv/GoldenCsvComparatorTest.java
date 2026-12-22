package com.msp.test.goldencsv;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class GoldenCsvComparatorTest {

    @Test
    void matchesReorderedColumnsWithinFloatTolerance() {
        String expected = "id,score,name\n1,99.500,Alice\n2,88.100,Bob";
        String actual = "name,id,score\nAlice,1,99.501\nBob,2,88.099";
        var res = GoldenCsvComparator.compare(expected, actual, 0.01);
        assertTrue(res.equal());
        assertTrue(res.differences().isEmpty());
    }

    @Test
    void reportsNumericAndStringMismatches() {
        String expected = "id,score\n1,10.0";
        String actual = "id,score\n1,10.5";
        var res = GoldenCsvComparator.compare(expected, actual, 0.01);
        assertFalse(res.equal());
        assertEquals(1, res.differences().size());
    }

    @Test
    void rejectsNegativeEpsilon() {
        assertThrows(IllegalArgumentException.class,
                () -> GoldenCsvComparator.compare("a\n1", "a\n1", -0.1));
    }
}
