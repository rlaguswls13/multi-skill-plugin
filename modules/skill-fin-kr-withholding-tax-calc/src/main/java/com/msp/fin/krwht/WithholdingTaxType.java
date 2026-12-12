package com.msp.fin.krwht;

import java.math.BigDecimal;

/**
 * Standard Korean withholding tax categories (원천징수 유형).
 */
public enum WithholdingTaxType {
    /** 사업소득: 3% 소득세 + 0.3% 지방소득세 = 3.3% (필요경비 공제 없음). */
    BUSINESS_INCOME_3_3(BigDecimal.ZERO, new BigDecimal("0.03"), new BigDecimal("0.10")),
    /** 기타소득: 필요경비 60% 공제 후 40% 과세표준에 20% 소득세 + 2% 지방소득세 = 실효 8.8%. */
    OTHER_INCOME_8_8(new BigDecimal("0.60"), new BigDecimal("0.20"), new BigDecimal("0.10")),
    /** 이자·배당소득: 14% 소득세 + 1.4% 지방소득세 = 15.4%. */
    INTEREST_DIVIDEND_15_4(BigDecimal.ZERO, new BigDecimal("0.14"), new BigDecimal("0.10")),
    /** 사용자 정의 세율. */
    CUSTOM(BigDecimal.ZERO, BigDecimal.ZERO, new BigDecimal("0.10"));

    private final BigDecimal necessaryExpenseRate;
    private final BigDecimal nationalIncomeTaxRate;
    private final BigDecimal localTaxRatio;

    WithholdingTaxType(
            BigDecimal necessaryExpenseRate,
            BigDecimal nationalIncomeTaxRate,
            BigDecimal localTaxRatio) {
        this.necessaryExpenseRate = necessaryExpenseRate;
        this.nationalIncomeTaxRate = nationalIncomeTaxRate;
        this.localTaxRatio = localTaxRatio;
    }

    public BigDecimal necessaryExpenseRate() {
        return necessaryExpenseRate;
    }

    public BigDecimal nationalIncomeTaxRate() {
        return nationalIncomeTaxRate;
    }

    public BigDecimal localTaxRatio() {
        return localTaxRatio;
    }
}
