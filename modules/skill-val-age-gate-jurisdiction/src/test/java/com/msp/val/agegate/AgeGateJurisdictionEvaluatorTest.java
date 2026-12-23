package com.msp.val.agegate;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class AgeGateJurisdictionEvaluatorTest {

    @Test
    void enforcesKorea14ConsentAnd19AdultRules() {
        LocalDate ref = LocalDate.of(2026, 12, 23);
        var teen = AgeGateJurisdictionEvaluator.evaluate(LocalDate.of(2012, 1, 1), ref, "KR"); // 14
        assertTrue(teen.meetsDigitalConsent());
        assertFalse(teen.isAdult());

        var eighteen = AgeGateJurisdictionEvaluator.evaluate(LocalDate.of(2008, 1, 1), ref, "KR"); // 18
        assertFalse(eighteen.isAdult());
    }

    @Test
    void enforcesUsCoppa13AndDeGdpr16() {
        LocalDate ref = LocalDate.of(2026, 12, 23);
        LocalDate dob14 = LocalDate.of(2012, 1, 1);
        assertTrue(AgeGateJurisdictionEvaluator.evaluate(dob14, ref, "US").meetsDigitalConsent());
        assertFalse(AgeGateJurisdictionEvaluator.evaluate(dob14, ref, "DE").meetsDigitalConsent());
    }

    @Test
    void rejectsFutureBirthDate() {
        assertThrows(IllegalArgumentException.class,
                () -> AgeGateJurisdictionEvaluator.evaluate(LocalDate.of(2030, 1, 1), LocalDate.of(2026, 1, 1), "KR"));
    }
}
