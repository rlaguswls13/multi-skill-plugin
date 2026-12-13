package com.msp.net.spf;

import java.util.Objects;

/**
 * Parsed SPF modifier term ({@code name=value}, e.g. {@code redirect=_spf.example.com}, {@code exp=explain._spf.example.com}).
 */
public record SpfModifier(
        String name,
        String value,
        String rawToken
) {
    public SpfModifier {
        Objects.requireNonNull(name, "name must not be null");
        Objects.requireNonNull(value, "value must not be null");
        Objects.requireNonNull(rawToken, "rawToken must not be null");
    }
}
