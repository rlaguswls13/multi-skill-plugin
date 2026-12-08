package com.msp.val.crlfguard;

/**
 * Single CRLF / line-splitting sequence detected during inspection.
 */
public record CrlfFinding(
        String type,
        int index,
        String matchedSequence
) {
}
