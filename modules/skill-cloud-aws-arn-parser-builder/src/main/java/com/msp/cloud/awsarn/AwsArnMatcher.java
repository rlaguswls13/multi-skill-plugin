package com.msp.cloud.awsarn;

import java.util.Objects;

/**
 * IAM-style wildcard matcher for AWS ARNs supporting {@code *} (zero or more characters)
 * and {@code ?} (exactly one character) per ARN segment, as well as global {@code *}.
 */
public final class AwsArnMatcher {

    private AwsArnMatcher() {
    }

    /**
     * Evaluates whether {@code candidateArn} matches {@code arnPattern}.
     * Returns {@code false} if {@code candidateArn} is not a valid ARN.
     */
    public static boolean matches(String arnPattern, String candidateArn) {
        if (arnPattern == null || candidateArn == null) {
            return false;
        }
        return AwsArn.tryParse(candidateArn)
                .map(parsed -> matches(arnPattern, parsed))
                .orElse(false);
    }

    /**
     * Evaluates whether a parsed {@link AwsArn} matches an IAM-style ARN wildcard pattern.
     */
    public static boolean matches(String arnPattern, AwsArn candidate) {
        if (arnPattern == null || arnPattern.isBlank() || candidate == null) {
            return false;
        }
        if ("*".equals(arnPattern.trim())) {
            return true;
        }
        String[] patternParts = arnPattern.split(":", 6);
        if (patternParts.length < 6 || !"arn".equals(patternParts[0])) {
            return false;
        }
        return wildcardMatch(patternParts[1], candidate.partition())
                && wildcardMatch(patternParts[2], candidate.service())
                && wildcardMatch(patternParts[3], candidate.region())
                && wildcardMatch(patternParts[4], candidate.accountId())
                && wildcardMatch(patternParts[5], candidate.resource());
    }

    /**
     * Linear-time iterative glob matcher supporting {@code *} and {@code ?}.
     */
    static boolean wildcardMatch(String pattern, String text) {
        Objects.requireNonNull(pattern);
        Objects.requireNonNull(text);
        int p = 0;
        int t = 0;
        int starIdx = -1;
        int matchIdx = 0;

        while (t < text.length()) {
            if (p < pattern.length() && (pattern.charAt(p) == '?' || pattern.charAt(p) == text.charAt(t))) {
                p++;
                t++;
            } else if (p < pattern.length() && pattern.charAt(p) == '*') {
                starIdx = p;
                matchIdx = t;
                p++;
            } else if (starIdx != -1) {
                p = starIdx + 1;
                matchIdx++;
                t = matchIdx;
            } else {
                return false;
            }
        }
        while (p < pattern.length() && pattern.charAt(p) == '*') {
            p++;
        }
        return p == pattern.length();
    }
}
