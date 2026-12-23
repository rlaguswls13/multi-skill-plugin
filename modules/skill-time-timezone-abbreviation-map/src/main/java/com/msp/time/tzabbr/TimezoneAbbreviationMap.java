package com.msp.time.tzabbr;

import java.time.ZoneId;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Disambiguating timezone abbreviation (KST/EST/PST/CST/IST/CET/CEST) to IANA ZoneId mapper.
 */
public final class TimezoneAbbreviationMap {

    private static final Map<String, List<String>> ABBR_TO_ZONES = Map.ofEntries(
            Map.entry("UTC", List.of("UTC")),
            Map.entry("GMT", List.of("Etc/GMT")),
            Map.entry("KST", List.of("Asia/Seoul")),
            Map.entry("JST", List.of("Asia/Tokyo")),
            Map.entry("EST", List.of("America/New_York")),
            Map.entry("EDT", List.of("America/New_York")),
            Map.entry("PST", List.of("America/Los_Angeles")),
            Map.entry("PDT", List.of("America/Los_Angeles")),
            Map.entry("MST", List.of("America/Denver")),
            Map.entry("CET", List.of("Europe/Berlin", "Europe/Paris")),
            Map.entry("CEST", List.of("Europe/Berlin", "Europe/Paris")),
            Map.entry("BST", List.of("Europe/London", "Asia/Dhaka")),
            Map.entry("CST", List.of("America/Chicago", "Asia/Shanghai", "America/Havana")),
            Map.entry("IST", List.of("Asia/Kolkata", "Europe/Dublin", "Asia/Jerusalem")),
            Map.entry("AEST", List.of("Australia/Sydney"))
    );

    private TimezoneAbbreviationMap() {
    }

    public static List<ZoneId> candidates(String abbreviation) {
        if (abbreviation == null || abbreviation.isBlank()) return List.of();
        List<String> ids = ABBR_TO_ZONES.get(abbreviation.trim().toUpperCase(Locale.ROOT));
        return ids == null ? List.of() : ids.stream().map(ZoneId::of).toList();
    }

    public static Optional<ZoneId> resolve(String abbreviation) {
        List<ZoneId> list = candidates(abbreviation);
        return list.isEmpty() ? Optional.empty() : Optional.of(list.get(0));
    }

    public static Optional<ZoneId> resolve(String abbreviation, String regionHint) {
        List<ZoneId> list = candidates(abbreviation);
        if (list.isEmpty()) return Optional.empty();
        if (regionHint != null && !regionHint.isBlank()) {
            String hint = regionHint.trim().toLowerCase(Locale.ROOT);
            for (ZoneId z : list) {
                if (z.getId().toLowerCase(Locale.ROOT).contains(hint)) {
                    return Optional.of(z);
                }
            }
        }
        return Optional.of(list.get(0));
    }
}
