package com.msp.http.acceptenc;

import java.util.Objects;
import java.util.Optional;

/**
 * Result of RFC 9110 {@code Accept-Encoding} content negotiation.
 *
 * @param selectedEncoding negotiated content-coding, or empty if {@code 406 Not Acceptable}
 * @param matchType        how the coding was matched
 * @param quality          effective client quality value ({@code 0.0} when not acceptable)
 * @param acceptable       {@code true} if an acceptable encoding (including {@code identity}) was found
 */
public record EncodingNegotiationResult(
        Optional<String> selectedEncoding,
        MatchType matchType,
        double quality,
        boolean acceptable
) {

    public enum MatchType {
        /** Matched an explicit coding in {@code Accept-Encoding}. */
        EXACT,
        /** Matched via wildcard {@code *} with {@code q > 0} (or absent header). */
        WILDCARD,
        /** Fell back to uncompressed {@code identity} encoding per RFC 9110 §12.5.3. */
        IDENTITY_DEFAULT,
        /** No acceptable encoding exists (e.g. {@code identity;q=0} or {@code *;q=0}); respond HTTP 406. */
        NOT_ACCEPTABLE
    }

    public EncodingNegotiationResult {
        Objects.requireNonNull(selectedEncoding, "selectedEncoding must not be null");
        Objects.requireNonNull(matchType, "matchType must not be null");
    }

    public static EncodingNegotiationResult matched(String coding, MatchType matchType, double quality) {
        return new EncodingNegotiationResult(Optional.of(coding), matchType, quality, true);
    }

    public static EncodingNegotiationResult notAcceptable() {
        return new EncodingNegotiationResult(Optional.empty(), MatchType.NOT_ACCEPTABLE, 0.0, false);
    }

    /**
     * Returns the value to set on the HTTP {@code Content-Encoding} response header,
     * or empty when {@code identity} is selected or negotiation failed.
     */
    public Optional<String> toContentEncodingHeader() {
        if (!acceptable || selectedEncoding.isEmpty() || "identity".equals(selectedEncoding.get())) {
            return Optional.empty();
        }
        return selectedEncoding;
    }
}
