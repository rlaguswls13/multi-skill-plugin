package com.msp.graph.stablemarriage;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class GaleShapleyMatcherTest {

    @Test
    void computesProposerOptimalStableMatching() {
        Map<String, List<String>> interns = new LinkedHashMap<>();
        interns.put("Alice", List.of("TeamA", "TeamB", "TeamC"));
        interns.put("Bob", List.of("TeamB", "TeamA", "TeamC"));
        interns.put("Cara", List.of("TeamA", "TeamB", "TeamC"));

        Map<String, List<String>> teams = new LinkedHashMap<>();
        teams.put("TeamA", List.of("Bob", "Alice", "Cara"));
        teams.put("TeamB", List.of("Alice", "Bob", "Cara"));
        teams.put("TeamC", List.of("Alice", "Bob", "Cara"));

        StableMatchingResult<String, String> result = GaleShapleyMatcher.match(interns, teams);

        assertEquals(3, result.matchedCount());
        assertEquals(Map.of("Alice", "TeamA", "Bob", "TeamB", "Cara", "TeamC"), result.proposerToAcceptor());
        assertTrue(result.unmatchedProposers().isEmpty());
        assertTrue(result.unmatchedAcceptors().isEmpty());
        assertTrue(GaleShapleyMatcher.isStable(interns, teams, result.proposerToAcceptor()));
    }

    @Test
    void demonstratesProposerOptimalityWhenRolesAreSwapped() {
        Map<String, List<String>> sideA = new LinkedHashMap<>();
        sideA.put("A1", List.of("B1", "B2"));
        sideA.put("A2", List.of("B2", "B1"));

        Map<String, List<String>> sideB = new LinkedHashMap<>();
        sideB.put("B1", List.of("A2", "A1"));
        sideB.put("B2", List.of("A1", "A2"));

        // When A proposes, A gets its first choices
        StableMatchingResult<String, String> aOptimal = GaleShapleyMatcher.match(sideA, sideB);
        assertEquals(Map.of("A1", "B1", "A2", "B2"), aOptimal.proposerToAcceptor());
        assertTrue(GaleShapleyMatcher.isStable(sideA, sideB, aOptimal.proposerToAcceptor()));

        // When B proposes, B gets its first choices
        StableMatchingResult<String, String> bOptimal = GaleShapleyMatcher.match(sideB, sideA);
        assertEquals(Map.of("B1", "A2", "B2", "A1"), bOptimal.proposerToAcceptor());
        assertTrue(GaleShapleyMatcher.isStable(sideB, sideA, bOptimal.proposerToAcceptor()));
    }

    @Test
    void handlesUnequalPartitionSizes() {
        Map<String, List<Integer>> applicants = new LinkedHashMap<>();
        applicants.put("P1", List.of(101, 102));
        applicants.put("P2", List.of(101, 102));
        applicants.put("P3", List.of(102, 101));

        Map<Integer, List<String>> slots = new LinkedHashMap<>();
        slots.put(101, List.of("P2", "P1", "P3"));
        slots.put(102, List.of("P3", "P2", "P1"));

        StableMatchingResult<String, Integer> result = GaleShapleyMatcher.match(applicants, slots);

        assertEquals(2, result.matchedCount());
        assertEquals(Map.of("P2", 101, "P3", 102), result.proposerToAcceptor());
        assertEquals(Set.of("P1"), result.unmatchedProposers());
        assertTrue(result.unmatchedAcceptors().isEmpty());
        assertTrue(GaleShapleyMatcher.isStable(applicants, slots, result.proposerToAcceptor()));
    }

    @Test
    void supportsIncompletePreferenceListsAndUnacceptablePairs() {
        Map<String, List<String>> proposers = new LinkedHashMap<>();
        proposers.put("P1", List.of("A1"));
        proposers.put("P2", List.of("A1", "A2"));
        proposers.put("P3", List.of("A2"));

        Map<String, List<String>> acceptors = new LinkedHashMap<>();
        acceptors.put("A1", List.of("P2"));        // A1 refuses P1
        acceptors.put("A2", List.of("P2", "P3"));  // A2 accepts P2 and P3

        StableMatchingResult<String, String> result = GaleShapleyMatcher.match(proposers, acceptors);

        assertEquals(2, result.matchedCount());
        assertEquals(Map.of("P2", "A1", "P3", "A2"), result.proposerToAcceptor());
        assertEquals(Set.of("P1"), result.unmatchedProposers());
        assertTrue(GaleShapleyMatcher.isStable(proposers, acceptors, result.proposerToAcceptor()));
    }

    @Test
    void detectsBlockingPairsAndInvalidMatchesInIsStable() {
        Map<String, List<String>> proposers = new LinkedHashMap<>();
        proposers.put("P1", List.of("A1", "A2"));
        proposers.put("P2", List.of("A1", "A2"));

        Map<String, List<String>> acceptors = new LinkedHashMap<>();
        acceptors.put("A1", List.of("P1", "P2"));
        acceptors.put("A2", List.of("P1", "P2"));

        // Unstable: (P1, A1) form a blocking pair!
        assertFalse(GaleShapleyMatcher.isStable(proposers, acceptors, Map.of("P1", "A2", "P2", "A1")));
        // Stable
        assertTrue(GaleShapleyMatcher.isStable(proposers, acceptors, Map.of("P1", "A1", "P2", "A2")));
        // Invalid: duplicate acceptor assignment
        assertFalse(GaleShapleyMatcher.isStable(proposers, acceptors, Map.of("P1", "A1", "P2", "A1")));
    }

    @Test
    void rejectsNullOrDuplicatePreferences() {
        Map<String, List<String>> dup = Map.of("P1", List.of("A1", "A1"));
        Map<String, List<String>> valid = Map.of("A1", List.of("P1"));

        assertThrows(IllegalArgumentException.class, () -> GaleShapleyMatcher.match(null, valid));
        assertThrows(IllegalArgumentException.class, () -> GaleShapleyMatcher.match(dup, valid));
        assertThrows(IllegalArgumentException.class, () -> GaleShapleyMatcher.isStable(valid, valid, null));
    }
}
