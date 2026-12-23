package com.msp.time.datemask;

import java.time.LocalDate;

/**
 * Pure Java 21 birth-date and sensitive date redactor/generalizer (year-only, decade, age-band, masked ISO).
 */
public final class BirthDateMaskRedactor {

    public enum Policy { MASK_MONTH_DAY, MASK_DAY_ONLY, DECADE_BAND, AGE_BRACKET }

    private BirthDateMaskRedactor() {}

    public static String redact(LocalDate birthDate, Policy policy, LocalDate referenceDate) {
        if (birthDate == null || policy == null) throw new IllegalArgumentException("Date and policy required");
        return switch (policy) {
            case MASK_MONTH_DAY -> String.format("%04d-**-**", birthDate.getYear());
            case MASK_DAY_ONLY -> String.format("%04d-%02d-**", birthDate.getYear(), birthDate.getMonthValue());
            case DECADE_BAND -> {
                int decade = (birthDate.getYear() / 10) * 10;
                yield decade + "s";
            }
            case AGE_BRACKET -> {
                LocalDate ref = referenceDate != null ? referenceDate : LocalDate.now();
                int age = java.time.Period.between(birthDate, ref).getYears();
                if (age < 18) yield "UNDER_18";
                if (age < 30) yield "18-29";
                if (age < 40) yield "30-39";
                if (age < 50) yield "40-49";
                if (age < 65) yield "50-64";
                yield "65+";
            }
        };
    }

    public static String maskIsoDateString(String isoDate) {
        if (isoDate == null || !isoDate.matches("\\d{4}-\\d{2}-\\d{2}")) {
            throw new IllegalArgumentException("Expected yyyy-MM-dd");
        }
        return isoDate.substring(0, 4) + "-**-**";
    }
}
