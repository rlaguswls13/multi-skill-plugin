package com.msp.val.agegate;

import java.time.LocalDate;
import java.time.Period;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * Country/jurisdiction digital consent & adult age-gate evaluator (COPPA, GDPR, Korea, Japan).
 */
public final class AgeGateJurisdictionEvaluator {

    public record JurisdictionRule(String countryCode, int digitalConsentAge, int adultAge) {
    }

    public record AgeGateResult(int ageYears, boolean meetsDigitalConsent, boolean isAdult, JurisdictionRule rule) {
    }

    private static final Map<String, JurisdictionRule> RULES = Map.of(
            "KR", new JurisdictionRule("KR", 14, 19),
            "US", new JurisdictionRule("US", 13, 18),
            "GB", new JurisdictionRule("GB", 13, 18),
            "DE", new JurisdictionRule("DE", 16, 18),
            "FR", new JurisdictionRule("FR", 15, 18),
            "JP", new JurisdictionRule("JP", 15, 18),
            "EU", new JurisdictionRule("EU", 16, 18)
    );

    private static final JurisdictionRule DEFAULT_RULE = new JurisdictionRule("DEFAULT", 16, 18);

    private AgeGateJurisdictionEvaluator() {
    }

    public static AgeGateResult evaluate(LocalDate birthDate, LocalDate referenceDate, String countryCode) {
        Objects.requireNonNull(birthDate, "birthDate must not be null");
        Objects.requireNonNull(referenceDate, "referenceDate must not be null");
        if (birthDate.isAfter(referenceDate)) {
            throw new IllegalArgumentException("birthDate cannot be after referenceDate");
        }
        int age = Period.between(birthDate, referenceDate).getYears();
        String code = countryCode == null ? "" : countryCode.trim().toUpperCase(Locale.ROOT);
        JurisdictionRule rule = RULES.getOrDefault(code, DEFAULT_RULE);
        return new AgeGateResult(age, age >= rule.digitalConsentAge(), age >= rule.adultAge(), rule);
    }
}
