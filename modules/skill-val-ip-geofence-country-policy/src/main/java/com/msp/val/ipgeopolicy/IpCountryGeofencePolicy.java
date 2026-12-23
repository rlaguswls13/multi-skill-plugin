package com.msp.val.ipgeopolicy;

import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Pure Java 21 country-code geofencing access policy supporting allowlist and blocklist modes.
 */
public final class IpCountryGeofencePolicy {

    public enum Mode {
        ALLOWLIST, BLOCKLIST
    }

    private final Mode mode;
    private final Set<String> countries;
    private final boolean denyUnknown;

    private IpCountryGeofencePolicy(Mode mode, Set<String> countries, boolean denyUnknown) {
        this.mode = mode;
        this.countries = countries.stream()
                .map(c -> c.trim().toUpperCase(Locale.ROOT))
                .collect(Collectors.toUnmodifiableSet());
        this.denyUnknown = denyUnknown;
    }

    public static IpCountryGeofencePolicy allowOnly(Set<String> countries, boolean denyUnknown) {
        Objects.requireNonNull(countries, "countries must not be null");
        return new IpCountryGeofencePolicy(Mode.ALLOWLIST, countries, denyUnknown);
    }

    public static IpCountryGeofencePolicy block(Set<String> countries, boolean denyUnknown) {
        Objects.requireNonNull(countries, "countries must not be null");
        return new IpCountryGeofencePolicy(Mode.BLOCKLIST, countries, denyUnknown);
    }

    public boolean isAllowed(String countryCode) {
        if (countryCode == null || countryCode.isBlank()) {
            return !denyUnknown;
        }
        String norm = countryCode.trim().toUpperCase(Locale.ROOT);
        return mode == Mode.ALLOWLIST ? countries.contains(norm) : !countries.contains(norm);
    }
}
