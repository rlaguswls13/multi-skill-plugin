package com.msp.val.ruleengine;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class ForwardChainingRuleEngineTest {

    @Test
    void salienceOrderingFiresHigherSalienceFirst() {
        ForwardChainingRuleEngine engine = ForwardChainingRuleEngine.builder()
                .mode(ExecutionMode.MULTI_PASS_CONVERGENCE)
                .fireOnceRule("r-low", 10, ctx -> true, ctx -> ctx.set("trace", ctx.get("trace") + "L"))
                .fireOnceRule("r-high", 100, ctx -> true, ctx -> ctx.set("trace", ctx.get("trace") + "H"))
                .fireOnceRule("r-mid", 50, ctx -> true, ctx -> ctx.set("trace", ctx.get("trace") + "M"))
                .build();

        RuleExecutionReport report = engine.execute(Map.of("trace", ""));
        assertTrue(report.converged());
        assertEquals(List.of("r-high", "r-mid", "r-low"), report.firedRuleIds());
        assertEquals("HML", report.finalFacts().get("trace"));
    }

    @Test
    void stopOnFirstMatchFiresOnlyTopMatchingRule() {
        ForwardChainingRuleEngine engine = ForwardChainingRuleEngine.builder()
                .mode(ExecutionMode.STOP_ON_FIRST_MATCH)
                .rule("r-bronze", 10, ctx -> ctx.getDouble("spend", 0) >= 100, ctx -> ctx.set("tier", "BRONZE"))
                .rule("r-gold", 100, ctx -> ctx.getDouble("spend", 0) >= 1000, ctx -> ctx.set("tier", "GOLD"))
                .rule("r-silver", 50, ctx -> ctx.getDouble("spend", 0) >= 500, ctx -> ctx.set("tier", "SILVER"))
                .build();

        RuleExecutionReport report = engine.execute(Map.of("spend", 1200));
        assertTrue(report.converged());
        assertEquals(List.of("r-gold"), report.firedRuleIds());
        assertEquals("GOLD", report.finalFacts().get("tier"));
    }

    @Test
    void multiPassConvergenceChainsDerivedFactsAcrossPasses() {
        ForwardChainingRuleEngine engine = ForwardChainingRuleEngine.builder()
                .mode(ExecutionMode.MULTI_PASS_CONVERGENCE)
                // Higher salience rule depends on a fact derived by lower salience rule in pass 1
                .rule("r-approve-credit", 100,
                        ctx -> "GOLD".equals(ctx.get("tier")) && !ctx.contains("creditLimit"),
                        ctx -> ctx.set("creditLimit", 50_000))
                .rule("r-classify-tier", 50,
                        ctx -> ctx.getDouble("annualSpend", 0) >= 10_000 && !ctx.contains("tier"),
                        ctx -> ctx.set("tier", "GOLD"))
                .build();

        RuleExecutionReport report = engine.execute(Map.of("annualSpend", 15_000));
        assertTrue(report.converged());
        assertFalse(report.maxIterationsReached());
        assertEquals(List.of("r-classify-tier", "r-approve-credit"), report.firedRuleIds());
        assertEquals("GOLD", report.finalFacts().get("tier"));
        assertEquals(50_000, report.finalFacts().get("creditLimit"));
        assertEquals(3, report.iterations()); // pass 1 derives tier, pass 2 derives creditLimit, pass 3 converges
    }

    @Test
    void maxIterationLoopGuardStopsOscillatingRulesSafely() {
        ForwardChainingRuleEngine safeEngine = ForwardChainingRuleEngine.builder()
                .mode(ExecutionMode.MULTI_PASS_CONVERGENCE)
                .maxIterations(5)
                .rule("r-toggle", 10, ctx -> true, ctx -> ctx.set("flag", !ctx.getBoolean("flag", false)))
                .build();

        RuleExecutionReport report = safeEngine.execute(Map.of("flag", false));
        assertFalse(report.converged());
        assertTrue(report.maxIterationsReached());
        assertEquals(5, report.iterations());

        ForwardChainingRuleEngine strictEngine = ForwardChainingRuleEngine.builder()
                .mode(ExecutionMode.MULTI_PASS_CONVERGENCE)
                .maxIterations(3)
                .failOnMaxIterations(true)
                .rule("r-inc", 10, ctx -> true, ctx -> ctx.set("n", (int) ctx.getDouble("n", 0) + 1))
                .build();

        assertThrows(IllegalStateException.class, () -> strictEngine.execute(Map.of("n", 0)));
    }

    @Test
    void fireOncePreventsRetriggeringOnSubsequentPasses() {
        ForwardChainingRuleEngine engine = ForwardChainingRuleEngine.builder()
                .mode(ExecutionMode.MULTI_PASS_CONVERGENCE)
                .fireOnceRule("r-welcome-bonus", 50,
                        ctx -> ctx.getDouble("balance", 0) >= 0,
                        ctx -> ctx.set("balance", ctx.getDouble("balance", 0) + 100.0))
                .build();

        RuleExecutionReport report = engine.execute(Map.of("balance", 50.0));
        assertTrue(report.converged());
        assertEquals(List.of("r-welcome-bonus"), report.firedRuleIds());
        assertEquals(150.0, report.finalFacts().get("balance"));
    }

    @Test
    void rejectsInvalidConfigAndDuplicateRuleIds() {
        assertThrows(IllegalArgumentException.class, () -> ForwardChainingRuleEngine.builder().maxIterations(0).build());
        assertThrows(IllegalArgumentException.class, () -> ForwardChainingRuleEngine.builder()
                .rule("dup", 1, ctx -> true, ctx -> {})
                .rule("dup", 2, ctx -> true, ctx -> {})
                .build());
    }
}
