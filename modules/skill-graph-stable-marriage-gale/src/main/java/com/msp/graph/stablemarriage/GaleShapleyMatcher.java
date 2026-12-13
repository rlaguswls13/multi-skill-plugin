package com.msp.graph.stablemarriage;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;

/**
 * Gale-Shapley proposer-optimal Deferred Acceptance algorithm for Stable Matching.
 *
 * <p>Supports generic typed proposers ({@code P}) and acceptors ({@code A}),
 * unequal partition sizes, and incomplete preference lists (omitted partners are considered unacceptable).
 */
public final class GaleShapleyMatcher {

    private GaleShapleyMatcher() {
    }

    /**
     * Computes the proposer-optimal stable matching using Gale-Shapley Deferred Acceptance.
     *
     * @param proposerPreferences map of each proposer to their ranked list of acceptable acceptors (most preferred first)
     * @param acceptorPreferences map of each acceptor to their ranked list of acceptable proposers (most preferred first)
     * @param <P>                 proposer type
     * @param <A>                 acceptor type
     * @return proposer-optimal stable matching result
     */
    public static <P, A> StableMatchingResult<P, A> match(
            Map<P, List<A>> proposerPreferences,
            Map<A, List<P>> acceptorPreferences
    ) {
        validatePreferences(proposerPreferences, "proposerPreferences");
        validatePreferences(acceptorPreferences, "acceptorPreferences");

        Map<A, Map<P, Integer>> acceptorRank = buildRankMaps(acceptorPreferences);
        Map<P, Integer> nextProposalIndex = new LinkedHashMap<>();
        Queue<P> freeProposers = new ArrayDeque<>();

        for (Map.Entry<P, List<A>> entry : proposerPreferences.entrySet()) {
            P proposer = entry.getKey();
            nextProposalIndex.put(proposer, 0);
            if (!entry.getValue().isEmpty()) {
                freeProposers.add(proposer);
            }
        }

        Map<P, A> proposerToAcceptor = new LinkedHashMap<>();
        Map<A, P> acceptorToProposer = new LinkedHashMap<>();

        while (!freeProposers.isEmpty()) {
            P proposer = freeProposers.poll();
            List<A> prefs = proposerPreferences.get(proposer);
            int idx = nextProposalIndex.get(proposer);
            if (idx >= prefs.size()) {
                continue;
            }
            nextProposalIndex.put(proposer, idx + 1);
            A candidate = prefs.get(idx);

            Map<P, Integer> candidateRanks = acceptorRank.get(candidate);
            if (candidateRanks == null || !candidateRanks.containsKey(proposer)) {
                // Candidate does not exist or considers proposer unacceptable
                if (idx + 1 < prefs.size()) {
                    freeProposers.add(proposer);
                }
                continue;
            }

            P currentPartner = acceptorToProposer.get(candidate);
            if (currentPartner == null) {
                proposerToAcceptor.put(proposer, candidate);
                acceptorToProposer.put(candidate, proposer);
            } else if (candidateRanks.get(proposer) < candidateRanks.get(currentPartner)) {
                proposerToAcceptor.remove(currentPartner);
                proposerToAcceptor.put(proposer, candidate);
                acceptorToProposer.put(candidate, proposer);
                if (nextProposalIndex.get(currentPartner) < proposerPreferences.get(currentPartner).size()) {
                    freeProposers.add(currentPartner);
                }
            } else {
                if (idx + 1 < prefs.size()) {
                    freeProposers.add(proposer);
                }
            }
        }

        // Preserve input order in output maps and unmatched sets
        Map<P, A> orderedP2A = new LinkedHashMap<>();
        Set<P> unmatchedProposers = new LinkedHashSet<>();
        for (P proposer : proposerPreferences.keySet()) {
            A matched = proposerToAcceptor.get(proposer);
            if (matched != null) {
                orderedP2A.put(proposer, matched);
            } else {
                unmatchedProposers.add(proposer);
            }
        }

        Map<A, P> orderedA2P = new LinkedHashMap<>();
        Set<A> unmatchedAcceptors = new LinkedHashSet<>();
        for (A acceptor : acceptorPreferences.keySet()) {
            P matched = acceptorToProposer.get(acceptor);
            if (matched != null) {
                orderedA2P.put(acceptor, matched);
            } else {
                unmatchedAcceptors.add(acceptor);
            }
        }

        return new StableMatchingResult<>(orderedP2A, orderedA2P, unmatchedProposers, unmatchedAcceptors);
    }

    /**
     * Verifies whether a candidate {@code matching} (proposer -> acceptor) is individually rational
     * and free of blocking pairs with respect to the given preference lists.
     */
    public static <P, A> boolean isStable(
            Map<P, List<A>> proposerPreferences,
            Map<A, List<P>> acceptorPreferences,
            Map<P, A> matching
    ) {
        validatePreferences(proposerPreferences, "proposerPreferences");
        validatePreferences(acceptorPreferences, "acceptorPreferences");
        if (matching == null) {
            throw new IllegalArgumentException("matching must not be null");
        }

        Map<P, Map<A, Integer>> proposerRank = buildRankMaps(proposerPreferences);
        Map<A, Map<P, Integer>> acceptorRank = buildRankMaps(acceptorPreferences);

        Map<A, P> reverse = new HashMap<>();
        for (Map.Entry<P, A> entry : matching.entrySet()) {
            P proposer = entry.getKey();
            A acceptor = entry.getValue();
            if (proposer == null || acceptor == null) {
                return false;
            }
            Map<A, Integer> pRanks = proposerRank.get(proposer);
            Map<P, Integer> aRanks = acceptorRank.get(acceptor);
            // Must be valid participants and mutually acceptable
            if (pRanks == null || aRanks == null || !pRanks.containsKey(acceptor) || !aRanks.containsKey(proposer)) {
                return false;
            }
            // Acceptor must not be matched to multiple proposers
            if (reverse.put(acceptor, proposer) != null) {
                return false;
            }
        }

        // Check for any blocking pair (p, a)
        for (Map.Entry<P, List<A>> entry : proposerPreferences.entrySet()) {
            P proposer = entry.getKey();
            A currentAcceptor = matching.get(proposer);
            int currentRankForProposer = currentAcceptor == null
                    ? Integer.MAX_VALUE
                    : proposerRank.get(proposer).get(currentAcceptor);

            for (A candidate : entry.getValue()) {
                int candidateRankForProposer = proposerRank.get(proposer).get(candidate);
                if (candidateRankForProposer >= currentRankForProposer) {
                    break; // Remaining candidates are no better than current partner
                }
                Map<P, Integer> candidateRanks = acceptorRank.get(candidate);
                if (candidateRanks == null || !candidateRanks.containsKey(proposer)) {
                    continue; // Candidate does not find proposer acceptable
                }
                P candidateCurrent = reverse.get(candidate);
                if (candidateCurrent == null) {
                    return false; // Blocking pair: candidate is unmatched and accepts proposer
                }
                if (candidateRanks.get(proposer) < candidateRanks.get(candidateCurrent)) {
                    return false; // Blocking pair: both strictly prefer each other over current partners
                }
            }
        }

        return true;
    }

    private static <K, V> void validatePreferences(Map<K, List<V>> preferences, String name) {
        if (preferences == null) {
            throw new IllegalArgumentException(name + " must not be null");
        }
        for (Map.Entry<K, List<V>> entry : preferences.entrySet()) {
            if (entry.getKey() == null) {
                throw new IllegalArgumentException(name + " must not contain null keys");
            }
            List<V> list = entry.getValue();
            if (list == null) {
                throw new IllegalArgumentException(name + " must not contain null preference list for " + entry.getKey());
            }
            Set<V> seen = new HashSet<>(list.size() * 2);
            for (V item : list) {
                if (item == null) {
                    throw new IllegalArgumentException(name + " contains null element for " + entry.getKey());
                }
                if (!seen.add(item)) {
                    throw new IllegalArgumentException(
                            name + " contains duplicate preference '" + item + "' for " + entry.getKey());
                }
            }
        }
    }

    private static <K, V> Map<K, Map<V, Integer>> buildRankMaps(Map<K, List<V>> preferences) {
        Map<K, Map<V, Integer>> rankMaps = new HashMap<>(preferences.size() * 2);
        for (Map.Entry<K, List<V>> entry : preferences.entrySet()) {
            List<V> list = entry.getValue();
            Map<V, Integer> ranks = new HashMap<>(list.size() * 2);
            for (int i = 0; i < list.size(); i++) {
                ranks.put(list.get(i), i);
            }
            rankMaps.put(entry.getKey(), ranks);
        }
        return rankMaps;
    }
}
