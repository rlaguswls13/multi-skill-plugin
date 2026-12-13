package com.msp.fin.amortization;

/**
 * Supported loan repayment methods.
 */
public enum RepaymentMethod {
    /** 원리금균등상환 — fixed total payment (principal + interest) each period. */
    EQUAL_INSTALLMENT,
    /** 원금균등상환 — fixed principal repayment each period with declining interest. */
    EQUAL_PRINCIPAL,
    /** 만기일시상환 — interest-only payments until maturity, full principal repaid at maturity. */
    BULLET
}
