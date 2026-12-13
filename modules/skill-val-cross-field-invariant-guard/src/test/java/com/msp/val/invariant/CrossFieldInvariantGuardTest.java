package com.msp.val.invariant;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CrossFieldInvariantGuardTest {

    record Campaign(
            LocalDate startDate,
            LocalDate endDate,
            BigDecimal minBudget,
            BigDecimal maxBudget,
            String couponCode,
            String referralCode,
            boolean invoiceRequested,
            String businessRegNo,
            double equityPct,
            double bondPct,
            double cashPct) {
    }

    record PasswordChange(String currentPassword, String newPassword, String confirmPassword) {
    }

    @Test
    void orderedValidatesDateAndNumericOrderingStrictAndInclusive() {
        CrossFieldInvariantGuard<Campaign> guard = CrossFieldInvariantGuard.<Campaign>builder()
                .ordered("campaignWindow", "startDate", Campaign::startDate, "endDate", Campaign::endDate, false,
                        "startDate must be strictly before endDate")
                .ordered("budgetRange", "minBudget", Campaign::minBudget, "maxBudget", Campaign::maxBudget, true,
                        "minBudget must be <= maxBudget")
                .build();

        Campaign valid = new Campaign(
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 31),
                BigDecimal.valueOf(100), BigDecimal.valueOf(100),
                null, null, false, null, 50, 30, 20);
        assertTrue(guard.evaluate(valid).isValid());

        Campaign invalid = new Campaign(
                LocalDate.of(2026, 2, 1), LocalDate.of(2026, 2, 1),
                BigDecimal.valueOf(500), BigDecimal.valueOf(200),
                null, null, false, null, 50, 30, 20);
        InvariantResult res = guard.evaluate(invalid);
        assertEquals(2, res.violationCount());
        assertEquals(List.of("campaignWindow", "budgetRange"), res.violatedRuleNames());
    }

    @Test
    void equalAndNotEqualFieldsValidatePasswordChangePolicy() {
        CrossFieldInvariantGuard<PasswordChange> guard = CrossFieldInvariantGuard.<PasswordChange>builder()
                .equalFields("passwordConfirmation", "newPassword", PasswordChange::newPassword,
                        "confirmPassword", PasswordChange::confirmPassword, "Passwords must match")
                .notEqualFields("passwordChanged", "currentPassword", PasswordChange::currentPassword,
                        "newPassword", PasswordChange::newPassword, "New password must differ from current")
                .build();

        assertTrue(guard.evaluate(new PasswordChange("oldPass1!", "newPass2@", "newPass2@")).isValid());

        InvariantResult mismatch = guard.evaluate(new PasswordChange("same1!", "same1!", "diff2@"));
        assertEquals(2, mismatch.violationCount());
        assertEquals("FIELDS_NOT_EQUAL", mismatch.violations().get(0).errorCode());
        assertEquals("FIELDS_MUST_DIFFER", mismatch.violations().get(1).errorCode());
    }

    @Test
    void xorEnforcesStrictAndOptionalMutualExclusion() {
        CrossFieldInvariantGuard<Campaign> strictXor = CrossFieldInvariantGuard.<Campaign>builder()
                .xor("promoExclusive", "couponCode", Campaign::couponCode,
                        "referralCode", Campaign::referralCode, true, "Provide exactly one of coupon or referral")
                .build();

        Campaign neither = new Campaign(null, null, null, null, "", null, false, null, 0, 0, 0);
        Campaign both = new Campaign(null, null, null, null, "SAVE10", "REF99", false, null, 0, 0, 0);
        Campaign onlyCoupon = new Campaign(null, null, null, null, "SAVE10", "  ", false, null, 0, 0, 0);

        assertFalse(strictXor.evaluate(neither).isValid());
        assertFalse(strictXor.evaluate(both).isValid());
        assertTrue(strictXor.evaluate(onlyCoupon).isValid());

        CrossFieldInvariantGuard<Campaign> atMostOne = CrossFieldInvariantGuard.<Campaign>builder()
                .xor("promoAtMostOne", "couponCode", Campaign::couponCode,
                        "referralCode", Campaign::referralCode, false, "Cannot combine coupon and referral")
                .build();
        assertTrue(atMostOne.evaluate(neither).isValid());
        assertFalse(atMostOne.evaluate(both).isValid());
    }

    @Test
    void requiredIfEnforcesConditionalFieldPresence() {
        CrossFieldInvariantGuard<Campaign> guard = CrossFieldInvariantGuard.<Campaign>builder()
                .requiredIf("taxInvoiceNeedsBrn", "invoiceRequested", Campaign::invoiceRequested,
                        "businessRegNo", Campaign::businessRegNo, "Business registration number required for tax invoice")
                .build();

        Campaign noInvoice = new Campaign(null, null, null, null, null, null, false, null, 0, 0, 0);
        Campaign missingBrn = new Campaign(null, null, null, null, null, null, true, "   ", 0, 0, 0);
        Campaign withBrn = new Campaign(null, null, null, null, null, null, true, "123-45-67890", 0, 0, 0);

        assertTrue(guard.evaluate(noInvoice).isValid());
        assertFalse(guard.evaluate(missingBrn).isValid());
        assertTrue(guard.evaluate(withBrn).isValid());
    }

    @Test
    void sumEqualsAndSumMaxValidatePercentageAllocationsAndCaps() {
        CrossFieldInvariantGuard<Campaign> guard = CrossFieldInvariantGuard.<Campaign>builder()
                .sumEquals("allocation100", List.of("equityPct", "bondPct", "cashPct"),
                        c -> List.of(c.equityPct(), c.bondPct(), c.cashPct()),
                        BigDecimal.valueOf(100), new BigDecimal("0.01"), "Allocation must sum to 100%")
                .sumMax("riskyCap", List.of("equityPct", "bondPct"),
                        c -> List.of(c.equityPct(), c.bondPct()),
                        BigDecimal.valueOf(85), "Equity + Bond must not exceed 85%")
                .build();

        Campaign ok = new Campaign(null, null, null, null, null, null, false, null, 60.0, 25.0, 15.0);
        assertTrue(guard.evaluate(ok).isValid());

        Campaign bad = new Campaign(null, null, null, null, null, null, false, null, 70.0, 25.0, 10.0);
        InvariantResult res = guard.evaluate(bad);
        assertEquals(2, res.violationCount());
        assertEquals("SUM_MISMATCH", res.violations().get(0).errorCode());
        assertEquals("SUM_EXCEEDS_MAX", res.violations().get(1).errorCode());
    }

    @Test
    void requireValidThrowsInvariantViolationExceptionOnFailureOrNull() {
        CrossFieldInvariantGuard<PasswordChange> guard = CrossFieldInvariantGuard.<PasswordChange>builder()
                .equalFields("match", "newPassword", PasswordChange::newPassword,
                        "confirmPassword", PasswordChange::confirmPassword, "Mismatch")
                .build();

        InvariantViolationException ex = assertThrows(InvariantViolationException.class,
                () -> guard.requireValid(new PasswordChange("a", "b", "c")));
        assertEquals(1, ex.result().violationCount());
        assertTrue(ex.getMessage().contains("match"));

        InvariantViolationException nullEx = assertThrows(InvariantViolationException.class,
                () -> guard.requireValid(null));
        assertEquals("NULL_TARGET", nullEx.result().violations().get(0).errorCode());
    }
}
