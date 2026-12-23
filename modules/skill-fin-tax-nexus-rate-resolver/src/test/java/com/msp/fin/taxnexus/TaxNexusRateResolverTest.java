package com.msp.fin.taxnexus;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

class TaxNexusRateResolverTest {

    @Test
    void selectsMostSpecificJurisdictionAndCategoryRule() {
        var resolver = new TaxNexusRateResolver()
                .addRule("KR", "*", "*", "0.10", "KR VAT")
                .addRule("US", "CA", "*", "0.0725", "CA Sales Tax")
                .addRule("US", "CA", "FOOD", "0.00", "CA Food Exempt");

        var kr = resolver.calculate(new BigDecimal("10000"), "KR", null, "SAAS", 0);
        assertEquals(new BigDecimal("1000"), kr.taxAmount());
        assertEquals("KR VAT", kr.matchedLabel());

        var caFood = resolver.calculate(new BigDecimal("100.00"), "US", "CA", "FOOD", 2);
        assertEquals(new BigDecimal("0.00"), caFood.taxAmount());
        assertEquals("CA Food Exempt", caFood.matchedLabel());
    }

    @Test
    void fallsBackToZeroWhenNoNexusRuleMatches() {
        var resolver = new TaxNexusRateResolver().addRule("KR", "*", "*", "0.10", "KR VAT");
        var quote = resolver.calculate(new BigDecimal("50.00"), "SG", "*", "SAAS", 2);
        assertEquals(new BigDecimal("0.00"), quote.taxAmount());
        assertEquals("EXEMPT", quote.matchedLabel());
    }

    @Test
    void rejectsNullAmount() {
        assertThrows(NullPointerException.class,
                () -> new TaxNexusRateResolver().calculate(null, "KR", "*", "*", 0));
    }
}
