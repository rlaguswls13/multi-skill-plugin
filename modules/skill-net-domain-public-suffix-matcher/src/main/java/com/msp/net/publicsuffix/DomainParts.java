package com.msp.net.publicsuffix;

import java.util.Optional;

/**
 * Structured decomposition of a domain name according to Public Suffix List (PSL) rules.
 *
 * @param normalizedDomain  lowercase domain without trailing dot (e.g. {@code "api.v2.naver.co.kr"})
 * @param publicSuffix      matched public suffix / eTLD (e.g. {@code "co.kr"})
 * @param registrableDomain registrable root domain / eTLD+1 (e.g. {@code "naver.co.kr"}), or {@code null} if input is itself a public suffix
 * @param subdomain         subdomain prefix before the registrable domain (e.g. {@code "api.v2"}), or empty string if none
 */
public record DomainParts(
        String normalizedDomain,
        String publicSuffix,
        String registrableDomain,
        String subdomain
) {
    /**
     * Returns {@code true} if the input domain is itself a public suffix (no registrable domain exists).
     */
    public boolean isPublicSuffixOnly() {
        return registrableDomain == null;
    }

    /**
     * Returns the registrable domain (eTLD+1) as an {@link Optional}.
     */
    public Optional<String> registrableDomainOptional() {
        return Optional.ofNullable(registrableDomain);
    }

    /**
     * Returns the subdomain as an {@link Optional}, empty if there is no subdomain.
     */
    public Optional<String> subdomainOptional() {
        return (subdomain == null || subdomain.isEmpty()) ? Optional.empty() : Optional.of(subdomain);
    }
}
