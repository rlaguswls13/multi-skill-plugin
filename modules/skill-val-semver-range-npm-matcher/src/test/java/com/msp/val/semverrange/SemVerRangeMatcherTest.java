package com.msp.val.semverrange;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class SemVerRangeMatcherTest {

    @Test
    void caretRangesFollowNpmCompatibilityRules() {
        assertTrue(SemVerRangeMatcher.satisfies("1.2.3", "^1.2.3"));
        assertTrue(SemVerRangeMatcher.satisfies("1.9.9", "^1.2.3"));
        assertFalse(SemVerRangeMatcher.satisfies("2.0.0", "^1.2.3"));
        assertFalse(SemVerRangeMatcher.satisfies("1.2.2", "^1.2.3"));

        // 0.x locks minor version
        assertTrue(SemVerRangeMatcher.satisfies("0.2.5", "^0.2.3"));
        assertFalse(SemVerRangeMatcher.satisfies("0.3.0", "^0.2.3"));

        // 0.0.x locks patch version
        assertTrue(SemVerRangeMatcher.satisfies("0.0.3", "^0.0.3"));
        assertFalse(SemVerRangeMatcher.satisfies("0.0.4", "^0.0.3"));
    }

    @Test
    void tildeRangesAllowPatchLevelUpdates() {
        assertTrue(SemVerRangeMatcher.satisfies("1.2.3", "~1.2.3"));
        assertTrue(SemVerRangeMatcher.satisfies("1.2.9", "~1.2.3"));
        assertFalse(SemVerRangeMatcher.satisfies("1.3.0", "~1.2.3"));
        assertTrue(SemVerRangeMatcher.satisfies("1.5.0", "~1"));
        assertFalse(SemVerRangeMatcher.satisfies("2.0.0", "~1"));
    }

    @Test
    void comparatorIntersectionAndHyphenRanges() {
        assertTrue(SemVerRangeMatcher.satisfies("1.0.0", ">=1.0.0 <2.0.0"));
        assertTrue(SemVerRangeMatcher.satisfies("1.9.9", ">=1.0.0 <2.0.0"));
        assertFalse(SemVerRangeMatcher.satisfies("2.0.0", ">=1.0.0 <2.0.0"));
        assertFalse(SemVerRangeMatcher.satisfies("0.9.9", ">=1.0.0 <2.0.0"));

        assertTrue(SemVerRangeMatcher.satisfies("2.3.4", "1.2.3 - 2.3.4"));
        assertFalse(SemVerRangeMatcher.satisfies("2.3.5", "1.2.3 - 2.3.4"));
    }

    @Test
    void xRangesAndWildcardMatching() {
        assertTrue(SemVerRangeMatcher.satisfies("1.2.0", "1.2.x"));
        assertTrue(SemVerRangeMatcher.satisfies("1.2.99", "1.2.x"));
        assertFalse(SemVerRangeMatcher.satisfies("1.3.0", "1.2.x"));

        assertTrue(SemVerRangeMatcher.satisfies("1.9.0", "1.x"));
        assertFalse(SemVerRangeMatcher.satisfies("2.0.0", "1.x"));

        assertTrue(SemVerRangeMatcher.satisfies("9.8.7", "*"));
    }

    @Test
    void orUnionRangesEvaluateAnyMatchingClause() {
        String range = "^1.2.0 || >=3.0.0 <4.0.0";
        assertTrue(SemVerRangeMatcher.satisfies("1.5.2", range));
        assertFalse(SemVerRangeMatcher.satisfies("2.1.0", range));
        assertTrue(SemVerRangeMatcher.satisfies("3.4.1", range));
        assertFalse(SemVerRangeMatcher.satisfies("4.0.0", range));
    }

    @Test
    void maxSatisfyingSelectsHighestMatchingVersion() {
        List<String> versions = List.of("0.9.0", "1.2.0", "1.2.9", "1.5.0", "2.0.0", "2.1.0");
        assertEquals(Optional.of("1.5.0"), SemVerRangeMatcher.maxSatisfying(versions, "^1.2.0"));
        assertEquals(Optional.of("1.2.9"), SemVerRangeMatcher.maxSatisfying(versions, "1.2.x"));
        assertEquals(Optional.of("2.1.0"), SemVerRangeMatcher.maxSatisfying(versions, "^1.2.0 || ^2.0.0"));
        assertEquals(Optional.empty(), SemVerRangeMatcher.maxSatisfying(versions, ">=3.0.0"));
    }

    @Test
    void prereleaseIsolationAndInvalidInputValidation() {
        assertFalse(SemVerRangeMatcher.satisfies("1.2.4-alpha.1", "^1.2.3"));
        assertTrue(SemVerRangeMatcher.satisfies("1.2.3-beta.2", ">=1.2.3-beta.1 <2.0.0"));
        assertFalse(SemVerRangeMatcher.satisfies("2.0.0-alpha.1", "^1.2.3"));

        assertThrows(IllegalArgumentException.class, () -> SemVerRangeMatcher.satisfies("not-a-version", "^1.0.0"));
        assertThrows(IllegalArgumentException.class, () -> SemVerRangeMatcher.satisfies("1.0.0", ""));
        assertThrows(IllegalArgumentException.class, () -> SemVerRangeMatcher.satisfies("1.0.0", "^1.0.0 || "));
        assertThrows(IllegalArgumentException.class, () -> SemVerRangeMatcher.maxSatisfying(null, "*"));
    }
}
