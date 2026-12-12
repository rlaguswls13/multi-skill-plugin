package com.msp.test.propcheck;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PropertyTesterTest {

    @Test
    void passingPropertyRunsAllConfiguredTrials() {
        PropertyTester tester = PropertyTester.withSeed(100L, 150);
        PropertyResult<Integer> result = tester.check(
                PropertyTester.ints(-500, 500),
                n -> (n + 0) == n && Math.abs((long) n) >= 0
        );

        assertTrue(result.passed());
        assertEquals(150, result.trialsRun());
        assertEquals(0, result.shrinkSteps());
        assertNull(result.minimalCounterexample());
    }

    @Test
    void integerBinarySearchShrinkerFindsExactMinimalBoundary() {
        PropertyTester tester = PropertyTester.withSeed(777L, 200);
        // Property fails for any integer >= 42
        PropertyResult<Integer> result = tester.check(
                PropertyTester.ints(0, 10_000),
                n -> n < 42
        );

        assertFalse(result.passed());
        assertNotNull(result.originalCounterexample());
        assertTrue(result.originalCounterexample() >= 42);
        assertEquals(42, result.minimalCounterexample());
        assertTrue(result.shrinkSteps() > 0);
    }

    @Test
    void stringShrinkerReducesFailingStringToMinimalSubstring() {
        PropertyTester tester = PropertyTester.withSeed(42L, 300);
        // Fails whenever string contains 'z'
        PropertyResult<String> result = tester.check(
                PropertyTester.strings(1, 30, "abcxyz"),
                s -> !s.contains("z")
        );

        assertFalse(result.passed());
        assertEquals("z", result.minimalCounterexample());
        assertTrue(result.originalCounterexample().length() >= 1);
    }

    @Test
    void listShrinkerRemovesUnneededElementsAndShrinksRemainingElement() {
        PropertyTester tester = PropertyTester.withSeed(99L, 200);
        // Fails if any element in the list is >= 50
        PropertyResult<List<Integer>> result = tester.check(
                PropertyTester.lists(PropertyTester.ints(0, 100), 0, 15),
                list -> list.stream().noneMatch(x -> x >= 50)
        );

        assertFalse(result.passed());
        List<Integer> minimal = result.minimalCounterexample();
        assertNotNull(minimal);
        assertEquals(List.of(50), minimal);
    }

    @Test
    void assertHoldsThrowsDetailedAssertionErrorAndIsDeterministicForSameSeed() {
        PropertyTester testerA = PropertyTester.withSeed(2026L, 100);
        PropertyTester testerB = PropertyTester.withSeed(2026L, 100);

        PropertyResult<Integer> resA = testerA.check(PropertyTester.ints(1, 500), n -> n < 25);
        PropertyResult<Integer> resB = testerB.check(PropertyTester.ints(1, 500), n -> n < 25);

        assertEquals(resA.originalCounterexample(), resB.originalCounterexample());
        assertEquals(resA.minimalCounterexample(), resB.minimalCounterexample());
        assertEquals(25, resA.minimalCounterexample());

        AssertionError error = assertThrows(AssertionError.class, () ->
                testerA.assertHolds(PropertyTester.ints(1, 500), n -> n < 25)
        );
        assertTrue(error.getMessage().contains("Minimal counterexample : 25"));
        assertTrue(error.getMessage().contains("seed=2026"));
    }

    @Test
    void invalidBoundsAndParametersThrowIllegalArgumentException() {
        assertThrows(IllegalArgumentException.class, () -> PropertyTester.ints(10, 5));
        assertThrows(IllegalArgumentException.class, () -> PropertyTester.strings(-1, 5));
        assertThrows(IllegalArgumentException.class, () -> PropertyTester.strings(0, 5, ""));
        assertThrows(IllegalArgumentException.class, () -> PropertyTester.withSeed(1L, 0));
    }
}
