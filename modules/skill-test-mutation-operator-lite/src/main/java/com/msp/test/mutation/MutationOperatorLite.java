package com.msp.test.mutation;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.BooleanSupplier;

/**
 * Generates source-level arithmetic/relational/conditional mutants and computes
 * mutation testing kill scores against a test predicate.
 */
public final class MutationOperatorLite {

    public record Mutant(String operator, String originalSnippet, String mutatedSnippet) {}

    public record MutationReport(int totalMutants, int killed, int survived) {
        public double mutationScore() {
            return totalMutants == 0 ? 1.0 : (double) killed / totalMutants;
        }
    }

    private static final String[][] REPLACEMENTS = {
            {" == ", " != "}, {" != ", " == "},
            {" >= ", " > "}, {" <= ", " < "},
            {" > ", " >= "}, {" < ", " <= "},
            {" + ", " - "}, {" - ", " + "},
            {" && ", " || "}, {" || ", " && "}
    };

    private MutationOperatorLite() {}

    public static List<Mutant> generateMutants(String expression) {
        Objects.requireNonNull(expression, "expression");
        List<Mutant> mutants = new ArrayList<>();
        for (String[] pair : REPLACEMENTS) {
            int idx = expression.indexOf(pair[0]);
            while (idx >= 0) {
                String mutated = expression.substring(0, idx) + pair[1] + expression.substring(idx + pair[0].length());
                mutants.add(new Mutant(pair[0].trim() + "->" + pair[1].trim(), expression, mutated));
                idx = expression.indexOf(pair[0], idx + pair[0].length());
            }
        }
        return mutants;
    }

    public static MutationReport evaluateSuite(List<BooleanSupplier> mutantTestRuns) {
        Objects.requireNonNull(mutantTestRuns, "mutantTestRuns");
        int killed = 0;
        for (BooleanSupplier suitePassesOnMutant : mutantTestRuns) {
            if (!suitePassesOnMutant.getAsBoolean()) killed++;
        }
        int total = mutantTestRuns.size();
        return new MutationReport(total, killed, total - killed);
    }
}
