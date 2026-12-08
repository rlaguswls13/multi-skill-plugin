package com.msp.test.pairwise;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class PairwiseGeneratorTest {

    @Test
    void threeByThreeByThreeMatrixAchievesFullPairCoverageWithCompactSize() {
        List<ParameterFactor> factors = List.of(
                ParameterFactor.of("os", "Linux", "macOS", "Windows"),
                ParameterFactor.of("browser", "Chrome", "Firefox", "Safari"),
                ParameterFactor.of("theme", "Light", "Dark", "HighContrast")
        );

        List<TestCase> suite = PairwiseGenerator.generate(factors);

        assertEquals(27, PairwiseGenerator.cartesianProductSize(factors));
        assertTrue(suite.size() <= 12, "Expected compact pairwise suite <= 12, got " + suite.size());
        assertTrue(PairwiseGenerator.verifyFullPairCoverage(factors, suite));
        assertEquals(27, PairwiseGenerator.countTotalPairs(factors));
    }

    @Test
    void heterogeneousMultiFactorMatrixReducesTestCountDramatically() {
        Map<String, List<?>> params = new LinkedHashMap<>();
        params.put("region", List.of("us-east", "eu-west", "ap-northeast"));
        params.put("db", List.of("PostgreSQL", "MySQL", "Oracle"));
        params.put("cache", List.of("Redis", "Memcached"));
        params.put("auth", List.of("JWT", "OAuth2"));
        params.put("tls", List.of("1.2", "1.3"));

        List<ParameterFactor> factors = params.entrySet().stream()
                .map(e -> ParameterFactor.ofList(e.getKey(), e.getValue()))
                .toList();

        List<TestCase> suite = PairwiseGenerator.generate(params);

        // Full Cartesian = 3 * 3 * 2 * 2 * 2 = 72
        assertEquals(72, PairwiseGenerator.cartesianProductSize(factors));
        assertTrue(suite.size() <= 15, "Expected <= 15 test cases, got " + suite.size());
        assertTrue(PairwiseGenerator.verifyFullPairCoverage(factors, suite));
        // Preserves original insertion order of parameter keys
        assertEquals(List.of("region", "db", "cache", "auth", "tls"),
                List.copyOf(suite.get(0).assignments().keySet()));
    }

    @Test
    void singleAndTwoFactorEdgeCasesWorkCorrectly() {
        List<ParameterFactor> oneFactor = List.of(ParameterFactor.of("env", "dev", "staging", "prod"));
        List<TestCase> oneSuite = PairwiseGenerator.generate(oneFactor);
        assertEquals(3, oneSuite.size());
        assertEquals("dev", oneSuite.get(0).getAsString("env"));

        List<ParameterFactor> twoFactors = List.of(
                ParameterFactor.of("a", 1, 2),
                ParameterFactor.of("b", "x", "y", "z")
        );
        List<TestCase> twoSuite = PairwiseGenerator.generate(twoFactors);
        assertEquals(6, twoSuite.size());
        assertTrue(PairwiseGenerator.verifyFullPairCoverage(twoFactors, twoSuite));
    }

    @Test
    void handlesSingleValueConstantFactorsMixedWithMultiValueFactors() {
        List<ParameterFactor> factors = List.of(
                ParameterFactor.of("protocol", "HTTPS"),
                ParameterFactor.of("method", "GET", "POST", "PUT"),
                ParameterFactor.of("payload", "empty", "small", "large"),
                ParameterFactor.of("compression", "none", "gzip")
        );

        List<TestCase> suite = PairwiseGenerator.generate(factors);

        assertTrue(PairwiseGenerator.verifyFullPairCoverage(factors, suite));
        assertTrue(suite.stream().allMatch(tc -> "HTTPS".equals(tc.get("protocol"))));
    }

    @Test
    void generationIsDeterministicAcrossRepeatedInvocations() {
        List<ParameterFactor> factors = List.of(
                ParameterFactor.of("p1", "A", "B", "C", "D"),
                ParameterFactor.of("p2", 1, 2, 3),
                ParameterFactor.of("p3", true, false),
                ParameterFactor.of("p4", "X", "Y", "Z")
        );

        List<TestCase> run1 = PairwiseGenerator.generate(factors);
        List<TestCase> run2 = PairwiseGenerator.generate(factors);

        assertEquals(run1, run2);
        assertTrue(PairwiseGenerator.verifyFullPairCoverage(factors, run1));
    }

    @Test
    void invalidInputsThrowIllegalArgumentException() {
        assertThrows(IllegalArgumentException.class, () -> PairwiseGenerator.generate(List.of()));
        assertThrows(IllegalArgumentException.class, () -> ParameterFactor.of(" ", "a"));
        assertThrows(IllegalArgumentException.class, () -> ParameterFactor.of("empty"));
        assertThrows(IllegalArgumentException.class, () -> PairwiseGenerator.generate(List.of(
                ParameterFactor.of("dup", "a", "b"),
                ParameterFactor.of("dup", "c", "d")
        )));
    }
}
