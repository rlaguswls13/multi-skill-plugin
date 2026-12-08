package com.msp.http.acceptenc;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Pure Java 21 RFC 9110 §12.5.3 {@code Accept-Encoding} parser and priority negotiator.
 * Supports modern codings ({@code br}, {@code zstd}, {@code gzip}, {@code deflate}, {@code identity}),
 * legacy aliases ({@code x-gzip}, {@code x-compress}), wildcards ({@code *}), and {@code q=0} exclusions.
 */
public final class AcceptEncodingNegotiator {

    private static final Pattern TOKEN_PATTERN = Pattern.compile("^[A-Za-z0-9!#$%&'*+\\-.^_`|~]+$");
    private static final Pattern QVALUE_PATTERN = Pattern.compile("^(?:0(?:\\.\\d{0,3})?|1(?:\\.0{0,3})?)$");

    private AcceptEncodingNegotiator() {
    }

    /**
     * Parses an {@code Accept-Encoding} header value into a priority-ordered immutable list of preferences.
     *
     * @param header raw {@code Accept-Encoding} header value (may be {@code null} or blank)
     * @return immutable list sorted by descending {@code q}, then non-wildcard before wildcard, then declaration order
     * @throws IllegalArgumentException if a coding token or {@code q}-value is malformed
     */
    public static List<EncodingPreference> parse(String header) {
        if (header == null || header.isBlank()) {
            return List.of();
        }

        String[] parts = header.split(",");
        Map<String, EncodingPreference> deduplicated = new LinkedHashMap<>();
        int order = 0;

        for (String rawPart : parts) {
            String trimmed = rawPart.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            String[] segments = trimmed.split(";");
            String rawCoding = segments[0].trim();
            if (rawCoding.isEmpty() || (!"*".equals(rawCoding) && !TOKEN_PATTERN.matcher(rawCoding).matches())) {
                throw new IllegalArgumentException("Invalid content-coding token: '" + rawCoding + "'");
            }
            String coding = EncodingPreference.normalizeCoding(rawCoding);

            double quality = 1.0;
            boolean qSeen = false;
            for (int i = 1; i < segments.length; i++) {
                String param = segments[i].trim();
                if (param.isEmpty()) {
                    continue;
                }
                int eq = param.indexOf('=');
                if (eq <= 0) {
                    throw new IllegalArgumentException("Malformed parameter in Accept-Encoding: '" + param + "'");
                }
                String paramName = param.substring(0, eq).trim();
                String paramValue = param.substring(eq + 1).trim();
                if ("q".equalsIgnoreCase(paramName)) {
                    if (qSeen) {
                        throw new IllegalArgumentException("Duplicate q parameter for coding: " + coding);
                    }
                    if (!QVALUE_PATTERN.matcher(paramValue).matches()) {
                        throw new IllegalArgumentException("Invalid q-value: '" + paramValue + "'");
                    }
                    quality = Double.parseDouble(paramValue);
                    qSeen = true;
                }
            }

            EncodingPreference candidate = new EncodingPreference(coding, quality, order++);
            EncodingPreference existing = deduplicated.get(coding);
            if (existing == null) {
                deduplicated.put(coding, candidate);
            } else if (candidate.isExcluded() || (!existing.isExcluded() && candidate.quality() > existing.quality())) {
                deduplicated.put(coding, candidate);
            }
        }

        List<EncodingPreference> result = new ArrayList<>(deduplicated.values());
        result.sort(Comparator
                .comparingDouble(EncodingPreference::quality).reversed()
                .thenComparing(EncodingPreference::isWildcard)
                .thenComparingInt(EncodingPreference::originalOrder));
        return List.copyOf(result);
    }

    /**
     * Negotiates the best content-coding given a client's {@code Accept-Encoding} header and
     * the server's supported encodings in server preference order (highest priority first).
     *
     * @param acceptEncodingHeader     raw client {@code Accept-Encoding} header (may be {@code null} or blank)
     * @param serverSupportedEncodings server-supported codings in server preference order (e.g. {@code ["br", "zstd", "gzip", "identity"]})
     * @return negotiation result indicating the selected coding, match type, quality, and acceptability
     */
    public static EncodingNegotiationResult negotiate(
            String acceptEncodingHeader,
            List<String> serverSupportedEncodings
    ) {
        Objects.requireNonNull(serverSupportedEncodings, "serverSupportedEncodings must not be null");

        List<String> normalizedServer = new ArrayList<>();
        for (String enc : serverSupportedEncodings) {
            if (enc != null && !enc.isBlank()) {
                String norm = EncodingPreference.normalizeCoding(enc);
                if (!normalizedServer.contains(norm)) {
                    normalizedServer.add(norm);
                }
            }
        }

        // RFC 9110 §12.5.3: If no Accept-Encoding header is present, the client has no preference.
        if (acceptEncodingHeader == null) {
            if (!normalizedServer.isEmpty()) {
                return EncodingNegotiationResult.matched(
                        normalizedServer.get(0),
                        EncodingNegotiationResult.MatchType.WILDCARD,
                        1.0
                );
            }
            return EncodingNegotiationResult.matched(
                    "identity",
                    EncodingNegotiationResult.MatchType.IDENTITY_DEFAULT,
                    1.0
            );
        }

        // RFC 9110 §12.5.3: An empty Accept-Encoding field value indicates the client does not want any content coding.
        if (acceptEncodingHeader.isBlank()) {
            return EncodingNegotiationResult.matched(
                    "identity",
                    EncodingNegotiationResult.MatchType.IDENTITY_DEFAULT,
                    1.0
            );
        }

        List<EncodingPreference> preferences = parse(acceptEncodingHeader);
        Map<String, EncodingPreference> byCoding = new LinkedHashMap<>();
        EncodingPreference wildcard = null;
        for (EncodingPreference pref : preferences) {
            if (pref.isWildcard()) {
                wildcard = pref;
            } else {
                byCoding.put(pref.coding(), pref);
            }
        }

        String bestCoding = null;
        double bestQuality = -1.0;
        EncodingNegotiationResult.MatchType bestMatchType = null;

        for (String serverCoding : normalizedServer) {
            EncodingPreference explicit = byCoding.get(serverCoding);
            double effectiveQ;
            EncodingNegotiationResult.MatchType matchType;

            if (explicit != null) {
                if (explicit.isExcluded()) {
                    continue;
                }
                effectiveQ = explicit.quality();
                matchType = EncodingNegotiationResult.MatchType.EXACT;
            } else if (wildcard != null) {
                if (wildcard.isExcluded()) {
                    continue;
                }
                effectiveQ = wildcard.quality();
                matchType = EncodingNegotiationResult.MatchType.WILDCARD;
            } else if ("identity".equals(serverCoding)) {
                // identity is implicitly acceptable unless excluded by identity;q=0 or *;q=0
                effectiveQ = 0.0001;
                matchType = EncodingNegotiationResult.MatchType.IDENTITY_DEFAULT;
            } else {
                continue;
            }

            if (effectiveQ > bestQuality) {
                bestQuality = effectiveQ;
                bestCoding = serverCoding;
                bestMatchType = matchType;
            }
        }

        if (bestCoding != null) {
            double reportedQ = bestMatchType == EncodingNegotiationResult.MatchType.IDENTITY_DEFAULT ? 1.0 : bestQuality;
            return EncodingNegotiationResult.matched(bestCoding, bestMatchType, reportedQ);
        }

        // Fallback to identity if neither identity;q=0 nor *;q=0 excluded it
        EncodingPreference identityPref = byCoding.get("identity");
        boolean identityExcluded = (identityPref != null && identityPref.isExcluded())
                || (identityPref == null && wildcard != null && wildcard.isExcluded());
        if (!identityExcluded) {
            double q = identityPref != null ? identityPref.quality()
                    : (wildcard != null ? wildcard.quality() : 1.0);
            return EncodingNegotiationResult.matched(
                    "identity",
                    EncodingNegotiationResult.MatchType.IDENTITY_DEFAULT,
                    q
            );
        }

        return EncodingNegotiationResult.notAcceptable();
    }

    /**
     * Convenience wrapper returning only the negotiated coding, or empty if HTTP 406 Not Acceptable.
     */
    public static Optional<String> negotiateBest(
            String acceptEncodingHeader,
            List<String> serverSupportedEncodings
    ) {
        return negotiate(acceptEncodingHeader, serverSupportedEncodings).selectedEncoding();
    }
}
