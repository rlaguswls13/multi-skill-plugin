package com.msp.http.acceptlang;

import com.msp.http.acceptlang.NegotiationResult.MatchType;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

/**
 * RFC 9110 Accept-Language best-locale negotiator supporting exact match,
 * prefix fallback ({@code ko-KR} -> {@code ko} and {@code ko} -> {@code ko-KR}),
 * explicit {@code q=0} exclusions, wildcard ({@code *}), and default fallback.
 */
public final class AcceptLanguageNegotiator {

    private AcceptLanguageNegotiator() {
    }

    /**
     * Negotiates the best supported locale for the given Accept-Language header.
     *
     * @param acceptLanguageHeader raw Accept-Language header value (nullable)
     * @param supportedLocales     non-empty list of server-supported locale tags (e.g., {@code ["ko", "en-US", "ja"]})
     * @param defaultLocale        fallback locale returned when no range matches
     * @return {@link NegotiationResult} describing the chosen locale and match strategy
     */
    public static NegotiationResult negotiate(
            String acceptLanguageHeader,
            List<String> supportedLocales,
            String defaultLocale
    ) {
        Objects.requireNonNull(supportedLocales, "supportedLocales");
        if (supportedLocales.isEmpty()) {
            throw new IllegalArgumentException("supportedLocales must not be empty");
        }
        if (defaultLocale == null || defaultLocale.isBlank()) {
            throw new IllegalArgumentException("defaultLocale must not be blank");
        }

        List<LanguageRange> ranges = AcceptLanguageParser.parse(acceptLanguageHeader);
        if (ranges.isEmpty()) {
            return new NegotiationResult(defaultLocale, 0.0, MatchType.DEFAULT_FALLBACK, null);
        }

        Set<String> rejectedLower = new HashSet<>();
        for (LanguageRange range : ranges) {
            if (range.isRejected()) {
                rejectedLower.add(range.tag().toLowerCase(Locale.ROOT));
            }
        }

        for (LanguageRange range : ranges) {
            if (range.isRejected()) {
                continue;
            }
            if (range.isWildcard()) {
                String wildcardMatch = findWildcardCandidate(supportedLocales, defaultLocale, rejectedLower);
                if (wildcardMatch != null) {
                    return new NegotiationResult(wildcardMatch, range.quality(), MatchType.WILDCARD, "*");
                }
                continue;
            }

            // 1. Exact case-insensitive match
            String exact = findExact(range.tag(), supportedLocales, rejectedLower);
            if (exact != null) {
                return new NegotiationResult(exact, range.quality(), MatchType.EXACT, range.tag());
            }

            // 2. Prefix fallback (strip subtags right-to-left: zh-Hans-CN -> zh-Hans -> zh; or ko -> ko-KR)
            String prefixMatch = findPrefixFallback(range.tag(), supportedLocales, rejectedLower);
            if (prefixMatch != null) {
                return new NegotiationResult(prefixMatch, range.quality(), MatchType.PREFIX_FALLBACK, range.tag());
            }
        }

        return new NegotiationResult(defaultLocale, 0.0, MatchType.DEFAULT_FALLBACK, null);
    }

    /**
     * Convenience wrapper returning only the negotiated locale tag.
     */
    public static String negotiateBestLocale(
            String acceptLanguageHeader,
            List<String> supportedLocales,
            String defaultLocale
    ) {
        return negotiate(acceptLanguageHeader, supportedLocales, defaultLocale).matchedLocale();
    }

    private static boolean isExcluded(String locale, Set<String> rejectedLower) {
        if (rejectedLower.isEmpty()) {
            return false;
        }
        String lower = locale.toLowerCase(Locale.ROOT);
        if (rejectedLower.contains("*") || rejectedLower.contains(lower)) {
            return true;
        }
        // Check if primary/prefix tag was explicitly rejected (e.g., "en;q=0" rejects "en-US")
        int dash = lower.lastIndexOf('-');
        while (dash > 0) {
            String prefix = lower.substring(0, dash);
            if (rejectedLower.contains(prefix)) {
                return true;
            }
            dash = prefix.lastIndexOf('-');
        }
        return false;
    }

    private static String findExact(String rangeTag, List<String> supported, Set<String> rejectedLower) {
        for (String candidate : supported) {
            if (candidate.equalsIgnoreCase(rangeTag) && !isExcluded(candidate, rejectedLower)) {
                return candidate;
            }
        }
        return null;
    }

    private static String findPrefixFallback(String rangeTag, List<String> supported, Set<String> rejectedLower) {
        // Case A: rangeTag is more specific than supported (e.g., ko-KR -> ko, zh-Hans-CN -> zh-Hans -> zh)
        String truncated = rangeTag;
        int dash = truncated.lastIndexOf('-');
        while (dash > 0) {
            truncated = truncated.substring(0, dash);
            for (String candidate : supported) {
                if (candidate.equalsIgnoreCase(truncated) && !isExcluded(candidate, rejectedLower)) {
                    return candidate;
                }
            }
            dash = truncated.lastIndexOf('-');
        }

        // Case B: supported is more specific than rangeTag (e.g., range "en" -> supported "en-US")
        String prefixWithDash = rangeTag.toLowerCase(Locale.ROOT) + "-";
        for (String candidate : supported) {
            if (candidate.toLowerCase(Locale.ROOT).startsWith(prefixWithDash)
                    && !isExcluded(candidate, rejectedLower)) {
                return candidate;
            }
        }
        return null;
    }

    private static String findWildcardCandidate(
            List<String> supported,
            String defaultLocale,
            Set<String> rejectedLower
    ) {
        for (String candidate : supported) {
            if (!isExcluded(candidate, rejectedLower)) {
                return candidate;
            }
        }
        if (!isExcluded(defaultLocale, rejectedLower)) {
            return defaultLocale;
        }
        return null;
    }
}
