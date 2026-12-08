package com.msp.http.acceptlang;

/**
 * Result of RFC 9110 Accept-Language content negotiation.
 */
public record NegotiationResult(
        String matchedLocale,
        double quality,
        MatchType matchType,
        String matchedRange
) {
    public enum MatchType {
        EXACT,
        PREFIX_FALLBACK,
        WILDCARD,
        DEFAULT_FALLBACK
    }
}
