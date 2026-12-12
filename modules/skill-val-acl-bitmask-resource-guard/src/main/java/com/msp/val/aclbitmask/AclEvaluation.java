package com.msp.val.aclbitmask;

/**
 * Detailed outcome of an ACL bitmask evaluation.
 */
public record AclEvaluation(
        boolean allowed,
        int effectiveAllowMask,
        int effectiveDenyMask,
        int effectiveMask,
        int missingMask,
        String reason
) {
}
