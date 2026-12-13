package com.msp.net.spf;

/**
 * RFC 7208 SPF mechanism types with DNS-lookup accounting metadata.
 */
public enum SpfMechanismType {
    ALL("all", false, false),
    INCLUDE("include", true, false),
    A("a", true, false),
    MX("mx", true, false),
    PTR("ptr", true, true),
    IP4("ip4", false, false),
    IP6("ip6", false, false),
    EXISTS("exists", true, false);

    private final String keyword;
    private final boolean countsTowardDnsLookup;
    private final boolean deprecated;

    SpfMechanismType(String keyword, boolean countsTowardDnsLookup, boolean deprecated) {
        this.keyword = keyword;
        this.countsTowardDnsLookup = countsTowardDnsLookup;
        this.deprecated = deprecated;
    }

    public String keyword() {
        return keyword;
    }

    /**
     * Per RFC 7208 §4.6.4, {@code include}, {@code a}, {@code mx}, {@code ptr}, and {@code exists}
     * count toward the 10-DNS-lookup limit.
     */
    public boolean countsTowardDnsLookup() {
        return countsTowardDnsLookup;
    }

    /**
     * Per RFC 7208 §5.5, {@code ptr} is deprecated ("do not use").
     */
    public boolean isDeprecated() {
        return deprecated;
    }

    public static SpfMechanismType fromKeyword(String keyword) {
        if (keyword == null) {
            return null;
        }
        String lower = keyword.toLowerCase(java.util.Locale.ROOT);
        for (SpfMechanismType type : values()) {
            if (type.keyword.equals(lower)) {
                return type;
            }
        }
        return null;
    }
}
