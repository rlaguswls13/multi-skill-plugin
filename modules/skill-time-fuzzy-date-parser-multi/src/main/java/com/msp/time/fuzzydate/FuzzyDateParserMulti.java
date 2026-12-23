package com.msp.time.fuzzydate;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Multi-format unstructured date string parser (ISO, dotted, slashed, English ordinals, Korean YMD).
 */
public final class FuzzyDateParserMulti {

    private static final List<DateTimeFormatter> FORMATTERS = List.of(
            DateTimeFormatter.ISO_LOCAL_DATE,
            DateTimeFormatter.ofPattern("yyyy.M.d"),
            DateTimeFormatter.ofPattern("yyyy/M/d"),
            DateTimeFormatter.ofPattern("yyyyMMdd"),
            DateTimeFormatter.ofPattern("yyyy년 M월 d일"),
            DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.ENGLISH),
            DateTimeFormatter.ofPattern("MMMM d, yyyy", Locale.ENGLISH),
            DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH),
            DateTimeFormatter.ofPattern("M/d/yyyy")
    );

    private FuzzyDateParserMulti() {
    }

    public static Optional<LocalDate> tryParse(String raw) {
        if (raw == null || raw.isBlank()) return Optional.empty();
        // Strip English ordinal suffixes: 1st, 2nd, 3rd, 4th..31st
        String cleaned = raw.trim()
                .replaceAll("(?<=\\d)(st|nd|rd|th)\\b", "")
                .replaceAll("\\s+", " ");
        for (DateTimeFormatter fmt : FORMATTERS) {
            try {
                return Optional.of(LocalDate.parse(cleaned, fmt));
            } catch (DateTimeParseException ignored) {
            }
        }
        return Optional.empty();
    }

    public static LocalDate parse(String raw) {
        return tryParse(raw).orElseThrow(() -> new IllegalArgumentException("Unable to parse date: " + raw));
    }
}
