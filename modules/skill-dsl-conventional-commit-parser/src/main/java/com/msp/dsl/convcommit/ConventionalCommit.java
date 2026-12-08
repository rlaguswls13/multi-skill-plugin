package com.msp.dsl.convcommit;

import java.util.List;
import java.util.Optional;

/**
 * Parsed Conventional Commits 1.0.0 representation.
 */
public record ConventionalCommit(
        String type,
        Optional<String> scope,
        boolean breaking,
        String description,
        Optional<String> body,
        List<CommitFooter> footers,
        Optional<String> breakingChangeNote
) {
    public ConventionalCommit {
        footers = List.copyOf(footers);
    }
}
