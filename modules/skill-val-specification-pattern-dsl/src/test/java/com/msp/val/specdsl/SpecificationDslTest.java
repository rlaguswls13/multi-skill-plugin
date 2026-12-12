package com.msp.val.specdsl;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SpecificationDslTest {

    record LoanApplicant(String name, int age, int creditScore, boolean blacklisted, double income) {
    }

    private final Specification<LoanApplicant> adult = Specification.of(
            "AdultAge",
            a -> a.age() >= 18,
            a -> "age " + a.age() + " >= 18",
            a -> "age " + a.age() + " is below 18");

    private final Specification<LoanApplicant> primeCredit = Specification.of(
            "PrimeCredit",
            a -> a.creditScore() >= 700,
            a -> "creditScore " + a.creditScore() + " >= 700",
            a -> "creditScore " + a.creditScore() + " < 700");

    private final Specification<LoanApplicant> highIncome = Specification.of(
            "HighIncome",
            a -> a.income() >= 100_000,
            a -> "income " + a.income() + " >= 100000",
            a -> "income " + a.income() + " < 100000");

    private final Specification<LoanApplicant> blacklisted = Specification.of(
            "Blacklisted",
            LoanApplicant::blacklisted);

    @Test
    void leafSpecificationExplainsPassAndFailReasons() {
        LoanApplicant young = new LoanApplicant("Tom", 16, 750, false, 50_000);
        EvaluationNode node = adult.explain(young);
        assertFalse(node.satisfied());
        assertEquals("LEAF", node.operator());
        assertEquals("age 16 is below 18", node.reason());
        assertEquals(List.of("age 16 is below 18"), node.unsatisfiedReasons());
    }

    @Test
    void andCompositionEvaluatesAllBranchesForFullExplanation() {
        Specification<LoanApplicant> eligible = adult.and("BasicEligibility", primeCredit);
        LoanApplicant candidate = new LoanApplicant("Bob", 17, 610, false, 40_000);

        assertFalse(eligible.isSatisfiedBy(candidate));
        EvaluationNode tree = eligible.explain(candidate);
        assertFalse(tree.satisfied());
        assertEquals("AND", tree.operator());
        assertEquals(2, tree.children().size());
        assertEquals(List.of("age 17 is below 18", "creditScore 610 < 700"), tree.unsatisfiedReasons());
    }

    @Test
    void orCompositionPassesWhenAnyBranchMatches() {
        Specification<LoanApplicant> creditOrIncome = primeCredit.or("FinancialStrength", highIncome);
        LoanApplicant richSubprime = new LoanApplicant("Jane", 32, 650, false, 150_000);

        assertTrue(creditOrIncome.isSatisfiedBy(richSubprime));
        EvaluationNode tree = creditOrIncome.explain(richSubprime);
        assertTrue(tree.satisfied());
        assertEquals("OR", tree.operator());
        assertTrue(tree.unsatisfiedReasons().isEmpty());
    }

    @Test
    void notNegationFlipsSatisfactionAndExplainsNegatedFailure() {
        Specification<LoanApplicant> cleanRecord = blacklisted.not("NotBlacklisted");
        LoanApplicant flagged = new LoanApplicant("Eve", 30, 800, true, 120_000);

        assertFalse(cleanRecord.isSatisfiedBy(flagged));
        EvaluationNode node = cleanRecord.explain(flagged);
        assertFalse(node.satisfied());
        assertEquals("NOT", node.operator());
        assertEquals(1, node.unsatisfiedReasons().size());
        assertTrue(node.unsatisfiedReasons().get(0).contains("Blacklisted"));
    }

    @Test
    void deeplyNestedDslAndFormatTreeWorkTogether() {
        Specification<LoanApplicant> loanPolicy = Specification.allOf("LoanApprovalPolicy", List.of(
                adult,
                Specification.anyOf("CreditOrIncome", List.of(primeCredit, highIncome)),
                blacklisted.not("CleanCompliance")
        ));

        LoanApplicant approved = new LoanApplicant("Alice", 29, 740, false, 70_000);
        assertTrue(loanPolicy.isSatisfiedBy(approved));
        String rendered = loanPolicy.explain(approved).formatTree();
        assertTrue(rendered.contains("[PASS] AND: LoanApprovalPolicy"));
        assertTrue(rendered.contains("[PASS] OR: CreditOrIncome"));
        assertTrue(rendered.contains("[PASS] NOT: CleanCompliance"));

        LoanApplicant rejected = new LoanApplicant("Mallory", 25, 600, true, 50_000);
        EvaluationNode failTree = loanPolicy.explain(rejected);
        assertFalse(failTree.satisfied());
        assertEquals(3, failTree.unsatisfiedReasons().size());
    }

    @Test
    void rejectsInvalidArguments() {
        assertThrows(IllegalArgumentException.class, () -> Specification.of("", x -> true));
        assertThrows(IllegalArgumentException.class, () -> Specification.of("valid", null));
        assertThrows(IllegalArgumentException.class, () -> Specification.allOf("empty", List.of()));
        assertThrows(IllegalArgumentException.class, () -> adult.and(null));
        assertThrows(IllegalArgumentException.class, () -> adult.or(null));
    }
}
