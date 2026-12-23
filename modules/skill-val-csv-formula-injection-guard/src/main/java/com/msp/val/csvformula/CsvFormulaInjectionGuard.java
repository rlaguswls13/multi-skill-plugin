package com.msp.val.csvformula;

import java.util.Objects;

/**
 * OWASP CSV/Excel formula injection (CWE-1236) detector and cell neutralizer.
 */
public final class CsvFormulaInjectionGuard {

    private CsvFormulaInjectionGuard() {
    }

    public static boolean isFormulaPayload(String cell) {
        if (cell == null || cell.isEmpty()) {
            return false;
        }
        char c = cell.charAt(0);
        return c == '=' || c == '+' || c == '-' || c == '@' || c == '\t' || c == '\r';
    }

    public static String neutralize(String cell) {
        Objects.requireNonNull(cell, "cell must not be null");
        return isFormulaPayload(cell) ? "'" + cell : cell;
    }
}
