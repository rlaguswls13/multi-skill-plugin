package com.msp.crypto.jwtaudscope;

import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;

/**
 * Matches JWT {@code aud} (audience) and hierarchical {@code scope}/{@code scp} claims
 * with wildcard segment support (e.g. {@code orders:*} matches {@code orders:read}, {@code *} matches all).
 */
public final class JwtAudienceScopeMatcher {

    private JwtAudienceScopeMatcher() {}

    public static boolean matchesAudience(Collection<String> tokenAudiences, String requiredAudience) {
        Objects.requireNonNull(requiredAudience, "requiredAudience");
        if (tokenAudiences == null || tokenAudiences.isEmpty()) {
            return false;
        }
        return tokenAudiences.contains(requiredAudience);
    }

    public static boolean matchesAnyAudience(Collection<String> tokenAudiences, Collection<String> allowedAudiences) {
        if (tokenAudiences == null || allowedAudiences == null) {
            return false;
        }
        for (String allowed : allowedAudiences) {
            if (tokenAudiences.contains(allowed)) {
                return true;
            }
        }
        return false;
    }

    public static Set<String> parseScopeString(String scopeClaim) {
        Set<String> result = new LinkedHashSet<>();
        if (scopeClaim == null || scopeClaim.isBlank()) {
            return result;
        }
        for (String token : scopeClaim.trim().split("\\s+")) {
            if (!token.isEmpty()) {
                result.add(token);
            }
        }
        return result;
    }

    public static boolean hasScope(Collection<String> grantedScopes, String requiredScope) {
        Objects.requireNonNull(requiredScope, "requiredScope");
        if (grantedScopes == null || grantedScopes.isEmpty()) {
            return false;
        }
        for (String granted : grantedScopes) {
            if (scopeImplies(granted, requiredScope)) {
                return true;
            }
        }
        return false;
    }

    public static boolean hasAllScopes(Collection<String> grantedScopes, Collection<String> requiredScopes) {
        Objects.requireNonNull(requiredScopes, "requiredScopes");
        for (String req : requiredScopes) {
            if (!hasScope(grantedScopes, req)) {
                return false;
            }
        }
        return true;
    }

    public static boolean scopeImplies(String granted, String required) {
        if (granted == null || required == null) {
            return false;
        }
        if (granted.equals("*") || granted.equals(required)) {
            return true;
        }
        String[] gParts = granted.split("[:.]");
        String[] rParts = required.split("[:.]");
        for (int i = 0; i < gParts.length; i++) {
            if (gParts[i].equals("**")) {
                return true;
            }
            if (i >= rParts.length) {
                return false;
            }
            if (gParts[i].equals("*")) {
                if (i == gParts.length - 1) {
                    return true;
                }
                continue;
            }
            if (!gParts[i].equals(rParts[i])) {
                return false;
            }
        }
        return gParts.length == rParts.length;
    }
}
