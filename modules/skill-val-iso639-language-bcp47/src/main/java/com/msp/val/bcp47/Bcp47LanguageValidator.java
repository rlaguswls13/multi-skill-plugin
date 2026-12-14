package com.msp.val.bcp47;

import java.util.IllformedLocaleException;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/**
 * Validates and canonicalizes ISO 639 language codes and RFC 5646 / BCP 47 language tags
 * (e.g. {@code ko-KR}, {@code zh-Hans-CN}, {@code en-US}).
 */
public final class Bcp47LanguageValidator {

    public record ParsedTag(String canonicalTag, String language, String script, String region) {}

    private static final Set<String> ISO_LANGUAGES = Set.of(Locale.getISOLanguages());

    private Bcp47LanguageValidator() {}

    public static Optional<ParsedTag> parse(String tag) {
        if (tag == null || tag.isBlank()) return Optional.empty();
        try {
            Locale locale = new Locale.Builder().setLanguageTag(tag.trim().replace('_', '-')).build();
            String lang = locale.getLanguage();
            if (lang.isEmpty() || !ISO_LANGUAGES.contains(lang)) return Optional.empty();
            return Optional.of(new ParsedTag(locale.toLanguageTag(), lang, locale.getScript(), locale.getCountry()));
        } catch (IllformedLocaleException e) {
            return Optional.empty();
        }
    }

    public static boolean isValid(String tag) {
        return parse(tag).isPresent();
    }
}
