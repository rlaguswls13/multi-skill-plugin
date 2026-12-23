package com.msp.val.csvformula;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CsvFormulaInjectionGuardTest {

    @Test
    void detectsAndNeutralizesDangerousPrefixes() {
        for (String p : new String[]{"=CMD|' /C calc'!A0", "+1+1", "-2+3", "@SUM(1)", "\tcmd", "\rcmd"}) {
            assertTrue(CsvFormulaInjectionGuard.isFormulaPayload(p));
            assertEquals("'" + p, CsvFormulaInjectionGuard.neutralize(p));
        }
    }

    @Test
    void leavesBenignValuesUnchanged() {
        assertFalse(CsvFormulaInjectionGuard.isFormulaPayload("hello"));
        assertEquals("hello", CsvFormulaInjectionGuard.neutralize("hello"));
    }

    @Test
    void handlesEmptyAndNullSafely() {
        assertFalse(CsvFormulaInjectionGuard.isFormulaPayload(""));
        assertFalse(CsvFormulaInjectionGuard.isFormulaPayload(null));
    }
}
