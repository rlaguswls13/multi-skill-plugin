package com.msp.graph.stablemarriage;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Immutable result of {@link GaleShapleyMatcher#match(Map, Map)}.
 *
 * @param proposerToAcceptor matched proposer -> acceptor pairs in deterministic order
 * @param acceptorToProposer matched acceptor -> proposer pairs in deterministic order
 * @param unmatchedProposers proposers who remained unmatched
 * @param unmatchedAcceptors acceptors who remained unmatched
 * @param <P>                proposer type
 * @param <A>                acceptor type
 */
public record StableMatchingResult<P, A>(
        Map<P, A> proposerToAcceptor,
        Map<A, P> acceptorToProposer,
        Set<P> unmatchedProposers,
        Set<A> unmatchedAcceptors
) {
    public StableMatchingResult {
        Objects.requireNonNull(proposerToAcceptor, "proposerToAcceptor must not be null");
        Objects.requireNonNull(acceptorToProposer, "acceptorToProposer must not be null");
        Objects.requireNonNull(unmatchedProposers, "unmatchedProposers must not be null");
        Objects.requireNonNull(unmatchedAcceptors, "unmatchedAcceptors must not be null");
        proposerToAcceptor = Collections.unmodifiableMap(new LinkedHashMap<>(proposerToAcceptor));
        acceptorToProposer = Collections.unmodifiableMap(new LinkedHashMap<>(acceptorToProposer));
        unmatchedProposers = Collections.unmodifiableSet(new LinkedHashSet<>(unmatchedProposers));
        unmatchedAcceptors = Collections.unmodifiableSet(new LinkedHashSet<>(unmatchedAcceptors));
    }

    public int matchedCount() {
        return proposerToAcceptor.size();
    }
}
