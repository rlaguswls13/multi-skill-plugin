package com.msp.fin.taxnexus;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Country, state/region, and product-category VAT/sales-tax nexus rate resolver.
 */
public final class TaxNexusRateResolver {

    public record TaxRule(String countryCode, String stateCode, String category, BigDecimal rate, String label) {
    }

    public record TaxQuote(BigDecimal netAmount, BigDecimal rate, BigDecimal taxAmount, BigDecimal grossAmount, String matchedLabel) {
    }

    private final List<TaxRule> rules = new ArrayList<>();

    public TaxNexusRateResolver addRule(String countryCode, String stateCode, String category, String rateDecimal, String label) {
        rules.add(new TaxRule(
                norm(countryCode), norm(stateCode), norm(category), new BigDecimal(rateDecimal),
                Objects.requireNonNull(label)));
        return this;
    }

    public TaxRule resolveRule(String countryCode, String stateCode, String category) {
        String c = norm(countryCode);
        String s = norm(stateCode);
        String cat = norm(category);

        TaxRule best = null;
        int bestSpecificity = -1;
        for (TaxRule r : rules) {
            if (!matches(r.countryCode(), c) || !matches(r.stateCode(), s) || !matches(r.category(), cat)) {
                continue;
            }
            int spec = (isWildcard(r.countryCode()) ? 0 : 4)
                    + (isWildcard(r.stateCode()) ? 0 : 2)
                    + (isWildcard(r.category()) ? 0 : 1);
            if (spec > bestSpecificity) {
                bestSpecificity = spec;
                best = r;
            }
        }
        return best != null ? best : new TaxRule("*", "*", "*", BigDecimal.ZERO, "EXEMPT");
    }

    public TaxQuote calculate(BigDecimal netAmount, String countryCode, String stateCode, String category, int scale) {
        Objects.requireNonNull(netAmount, "netAmount must not be null");
        TaxRule rule = resolveRule(countryCode, stateCode, category);
        BigDecimal tax = netAmount.multiply(rule.rate()).setScale(scale, RoundingMode.HALF_UP);
        return new TaxQuote(netAmount, rule.rate(), tax, netAmount.add(tax), rule.label());
    }

    private static boolean matches(String ruleVal, String actual) {
        return isWildcard(ruleVal) || ruleVal.equals(actual);
    }

    private static boolean isWildcard(String v) {
        return v == null || v.isEmpty() || "*".equals(v);
    }

    private static String norm(String v) {
        return v == null ? "*" : v.trim().toUpperCase(Locale.ROOT);
    }
}
