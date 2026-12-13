package com.msp.net.spf;

import java.util.Objects;

/**
 * Parsed SPF mechanism term (qualifier, type, optional value/domain/ip, optional IPv4/IPv6 CIDR).
 */
public record SpfMechanism(
        SpfQualifier qualifier,
        SpfMechanismType type,
        String value,
        Integer ipv4Cidr,
        Integer ipv6Cidr,
        String rawToken
) {
    public SpfMechanism {
        Objects.requireNonNull(qualifier, "qualifier must not be null");
        Objects.requireNonNull(type, "type must not be null");
        Objects.requireNonNull(rawToken, "rawToken must not be null");
    }
}
