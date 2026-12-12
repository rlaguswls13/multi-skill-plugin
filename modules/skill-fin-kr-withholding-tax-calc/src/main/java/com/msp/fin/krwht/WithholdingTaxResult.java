package com.msp.fin.krwht;

import java.util.Objects;

/**
 * Immutable breakdown of a Korean withholding tax calculation (KRW).
 */
public record WithholdingTaxResult(
        WithholdingTaxType taxType,
        long grossAmount,
        long necessaryExpense,
        long taxableBase,
        long nationalIncomeTax,
        long localIncomeTax,
        long totalWithholdingTax,
        long netPayAmount,
        boolean smallAmountExempt) {

    public WithholdingTaxResult {
        Objects.requireNonNull(taxType, "taxType must not be null");
    }
}
