package com.msp.net.publicsuffix;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/**
 * Pure Java 21 Public Suffix List (PSL) matcher and registrable root domain ({@code eTLD+1}) extractor.
 *
 * <p>Supports common gTLDs, multi-level ccTLDs ({@code co.kr}, {@code or.kr}, {@code co.uk},
 * {@code com.au}, {@code co.jp}, etc.), wildcard rules ({@code *.ck}), exception rules
 * ({@code !www.ck}), subdomain extraction, and custom rule registration via {@link #builder()}.</p>
 */
public final class PublicSuffixMatcher {

    private static final List<String> DEFAULT_RULES = List.of(
            // Common gTLDs
            "com", "net", "org", "edu", "gov", "mil", "int",
            "io", "dev", "app", "ai", "co", "me", "tv", "cc", "xyz", "info", "biz", "tech", "cloud",
            // South Korea (.kr)
            "kr", "co.kr", "or.kr", "go.kr", "ac.kr", "ne.kr", "re.kr", "pe.kr",
            "hs.kr", "ms.kr", "es.kr", "sc.kr", "kg.kr", "seoul.kr", "busan.kr", "incheon.kr",
            // United Kingdom (.uk)
            "uk", "co.uk", "org.uk", "ac.uk", "gov.uk", "me.uk", "ltd.uk", "plc.uk", "net.uk",
            // Australia (.au)
            "au", "com.au", "net.au", "org.au", "edu.au", "gov.au", "asn.au", "id.au",
            // Japan (.jp)
            "jp", "co.jp", "ne.jp", "or.jp", "go.jp", "ac.jp", "ed.jp", "gr.jp", "lg.jp", "ad.jp",
            "*.kawasaki.jp", "!city.kawasaki.jp",
            // China / Taiwan / Hong Kong / Singapore
            "cn", "com.cn", "net.cn", "org.cn", "gov.cn", "edu.cn", "ac.cn",
            "tw", "com.tw", "org.tw", "net.tw", "edu.tw", "gov.tw",
            "hk", "com.hk", "org.hk", "edu.hk", "gov.hk",
            "sg", "com.sg", "org.sg", "edu.sg", "gov.sg",
            // Other major ccTLDs & multi-level suffixes
            "de", "fr", "nl", "it", "es", "com.es", "nom.es", "org.es", "gob.es", "edu.es",
            "ca", "us", "br", "com.br", "org.br", "net.br", "gov.br", "edu.br",
            "nz", "co.nz", "net.nz", "org.nz", "govt.nz", "ac.nz",
            "in", "co.in", "net.in", "org.in", "gov.in", "ac.in",
            "za", "co.za", "org.za", "gov.za", "ac.za",
            "id", "co.id", "or.id", "ac.id", "go.id",
            "mx", "com.mx", "org.mx", "gob.mx", "edu.mx",
            "tr", "com.tr", "org.tr", "gov.tr", "edu.tr",
            "my", "com.my", "org.my", "gov.my", "edu.my",
            "vn", "com.vn", "org.vn", "gov.vn", "edu.vn",
            "th", "co.th", "or.th", "ac.th", "go.th",
            "ph", "com.ph", "org.ph", "gov.ph", "edu.ph",
            "ar", "com.ar", "org.ar", "gov.ar",
            "il", "co.il", "org.il", "ac.il", "gov.il",
            "pl", "com.pl", "net.pl", "org.pl",
            // PSL Wildcard & Exception standard examples
            "*.ck", "!www.ck"
    );

    private static final PublicSuffixMatcher DEFAULT_INSTANCE = builder().build();

    private final Set<String> exactRules;
    private final Set<String> wildcardRules;
    private final Set<String> exceptionRules;

    private PublicSuffixMatcher(Set<String> exactRules, Set<String> wildcardRules, Set<String> exceptionRules) {
        this.exactRules = Set.copyOf(exactRules);
        this.wildcardRules = Set.copyOf(wildcardRules);
        this.exceptionRules = Set.copyOf(exceptionRules);
    }

    /**
     * Returns the shared default matcher preloaded with common gTLDs and multi-level ccTLDs.
     */
    public static PublicSuffixMatcher defaultMatcher() {
        return DEFAULT_INSTANCE;
    }

    /**
     * Creates a new {@link Builder} preloaded with the built-in default rules.
     */
    public static Builder builder() {
        return new Builder(true);
    }

    /**
     * Creates an empty {@link Builder} with no preloaded rules.
     */
    public static Builder emptyBuilder() {
        return new Builder(false);
    }

    // --- Static convenience methods delegating to defaultMatcher() ---

    public static DomainParts parseDomain(String domain) {
        return DEFAULT_INSTANCE.parse(domain);
    }

    public static String extractPublicSuffix(String domain) {
        return DEFAULT_INSTANCE.publicSuffix(domain);
    }

    public static Optional<String> extractRegistrableDomain(String domain) {
        return DEFAULT_INSTANCE.registrableDomain(domain);
    }

    public static Optional<String> extractSubdomain(String domain) {
        return DEFAULT_INSTANCE.subdomain(domain);
    }

    // --- Instance API ---

    /**
     * Parses a domain name into its public suffix, registrable domain ({@code eTLD+1}), and subdomain.
     *
     * @throws IllegalArgumentException if the domain is null, blank, or syntactically malformed
     */
    public DomainParts parse(String domain) {
        String normalized = normalizeAndValidate(domain);
        String[] labels = normalized.split("\\.");
        int labelCount = labels.length;

        int suffixLabelCount = matchPublicSuffixLabelCount(labels);
        String publicSuffix = joinTail(labels, labelCount - suffixLabelCount);

        if (labelCount <= suffixLabelCount) {
            return new DomainParts(normalized, publicSuffix, null, "");
        }

        int regStart = labelCount - suffixLabelCount - 1;
        String registrable = joinTail(labels, regStart);
        String sub = (regStart == 0) ? "" : joinHead(labels, regStart);
        return new DomainParts(normalized, publicSuffix, registrable, sub);
    }

    /**
     * Returns the matched public suffix (eTLD) for the given domain.
     */
    public String publicSuffix(String domain) {
        return parse(domain).publicSuffix();
    }

    /**
     * Returns the registrable root domain ({@code eTLD+1}), or empty if the input is itself a public suffix.
     */
    public Optional<String> registrableDomain(String domain) {
        return parse(domain).registrableDomainOptional();
    }

    /**
     * Returns the subdomain portion preceding the registrable domain, or empty if none.
     */
    public Optional<String> subdomain(String domain) {
        return parse(domain).subdomainOptional();
    }

    /**
     * Returns {@code true} if the domain itself is a public suffix (cannot be registered directly).
     */
    public boolean isPublicSuffix(String domain) {
        return parse(domain).isPublicSuffixOnly();
    }

    private int matchPublicSuffixLabelCount(String[] labels) {
        int n = labels.length;

        // 1. Check exception rules (highest priority per PSL specification)
        for (int i = 0; i < n; i++) {
            String candidate = joinTail(labels, i);
            if (exceptionRules.contains(candidate)) {
                return Math.max(1, n - i - 1);
            }
        }

        // 2. Find longest matching exact or wildcard rule
        int longestMatch = 0;
        for (int i = 0; i < n; i++) {
            String candidate = joinTail(labels, i);
            int candidateLen = n - i;
            if (exactRules.contains(candidate)) {
                longestMatch = Math.max(longestMatch, candidateLen);
                break; // First hit from left is the longest possible match
            }
            if (i + 1 < n) {
                String parent = joinTail(labels, i + 1);
                if (wildcardRules.contains(parent)) {
                    longestMatch = Math.max(longestMatch, candidateLen);
                    break;
                }
            }
        }

        // 3. Prevailing default rule "*": rightmost single label
        return longestMatch > 0 ? longestMatch : 1;
    }

    private static String normalizeAndValidate(String domain) {
        if (domain == null) {
            throw new IllegalArgumentException("Domain must not be null");
        }
        String trimmed = domain.trim().toLowerCase(Locale.ROOT);
        if (trimmed.endsWith(".")) {
            trimmed = trimmed.substring(0, trimmed.length() - 1);
        }
        if (trimmed.isEmpty()) {
            throw new IllegalArgumentException("Domain must not be blank");
        }
        if (trimmed.startsWith(".") || trimmed.contains("..") || trimmed.contains(" ")) {
            throw new IllegalArgumentException("Malformed domain name: " + domain);
        }
        String[] labels = trimmed.split("\\.", -1);
        for (String label : labels) {
            if (label.isEmpty() || label.length() > 63 || label.startsWith("-") || label.endsWith("-")) {
                throw new IllegalArgumentException("Invalid DNS label '" + label + "' in domain: " + domain);
            }
            for (int i = 0; i < label.length(); i++) {
                char c = label.charAt(i);
                boolean asciiValid = (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == '-' || c == '_';
                boolean unicodeValid = c > 0x7F && !Character.isWhitespace(c) && !Character.isISOControl(c);
                if (!asciiValid && !unicodeValid) {
                    throw new IllegalArgumentException("Invalid character '" + c + "' in domain: " + domain);
                }
            }
        }
        return trimmed;
    }

    private static String joinTail(String[] labels, int startIdx) {
        StringBuilder sb = new StringBuilder();
        for (int i = startIdx; i < labels.length; i++) {
            if (i > startIdx) {
                sb.append('.');
            }
            sb.append(labels[i]);
        }
        return sb.toString();
    }

    private static String joinHead(String[] labels, int endExclusive) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < endExclusive; i++) {
            if (i > 0) {
                sb.append('.');
            }
            sb.append(labels[i]);
        }
        return sb.toString();
    }

    /**
     * Builder for creating customized {@link PublicSuffixMatcher} instances with additional
     * private or organizational suffix rules (e.g. {@code "github.io"}, {@code "s3.amazonaws.com"}).
     */
    public static final class Builder {
        private final Set<String> exactRules = new HashSet<>();
        private final Set<String> wildcardRules = new HashSet<>();
        private final Set<String> exceptionRules = new HashSet<>();

        private Builder(boolean loadDefaults) {
            if (loadDefaults) {
                addRules(DEFAULT_RULES);
            }
        }

        /**
         * Adds a single PSL rule: exact ({@code "co.kr"}), wildcard ({@code "*.ck"}),
         * or exception ({@code "!www.ck"}). Comments ({@code //}) and blank lines are ignored.
         */
        public Builder addRule(String rawRule) {
            if (rawRule == null) {
                return this;
            }
            String rule = rawRule.trim().toLowerCase(Locale.ROOT);
            if (rule.isEmpty() || rule.startsWith("//")) {
                return this;
            }
            if (rule.startsWith("!")) {
                String body = rule.substring(1).trim();
                if (body.isEmpty()) {
                    throw new IllegalArgumentException("Invalid exception rule: " + rawRule);
                }
                exceptionRules.add(body);
            } else if (rule.startsWith("*.")) {
                String body = rule.substring(2).trim();
                if (body.isEmpty()) {
                    throw new IllegalArgumentException("Invalid wildcard rule: " + rawRule);
                }
                wildcardRules.add(body);
            } else {
                exactRules.add(rule);
            }
            return this;
        }

        public Builder addRules(Collection<String> rules) {
            if (rules != null) {
                for (String rule : rules) {
                    addRule(rule);
                }
            }
            return this;
        }

        public PublicSuffixMatcher build() {
            return new PublicSuffixMatcher(exactRules, wildcardRules, exceptionRules);
        }
    }
}
