package com.msp.val.decisiontable;

/**
 * DMN-style hit policies governing how matching decision table rules are resolved.
 */
public enum HitPolicy {
    /** Returns the first matching rule in definition order. */
    FIRST,
    /** Expects at most one matching rule; throws {@link UniqueHitPolicyViolationException} if multiple rules match. */
    UNIQUE,
    /** Returns the matching rule with the highest numeric priority (definition order breaks ties). */
    PRIORITY,
    /** Collects all matching rules' outputs in definition order. */
    COLLECT
}
