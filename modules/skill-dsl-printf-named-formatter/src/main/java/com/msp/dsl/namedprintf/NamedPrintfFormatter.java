package com.msp.dsl.namedprintf;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Formats Python/Go-style named printf templates such as {@code "User %(name)s paid %(amount).2f (code=%(code)04d)"}
 * by translating named specifiers into positional {@link String#format(Locale, String, Object...)} calls.
 */
public final class NamedPrintfFormatter {

    private static final Pattern NAMED_SPEC = Pattern.compile("%%|%\\(([A-Za-z0-9_.-]+)\\)([#\\-+ 0,(]*\\d*(?:\\.\\d+)?[a-zA-Z])");

    private NamedPrintfFormatter() {}

    public static String format(String template, Map<String, ?> values) {
        return format(Locale.ROOT, template, values);
    }

    public static String format(Locale locale, String template, Map<String, ?> values) {
        Objects.requireNonNull(locale, "locale");
        Objects.requireNonNull(template, "template");
        Objects.requireNonNull(values, "values");

        Matcher m = NAMED_SPEC.matcher(template);
        StringBuilder positional = new StringBuilder();
        List<Object> args = new ArrayList<>();
        while (m.find()) {
            if (m.group(0).equals("%%")) {
                m.appendReplacement(positional, "%%");
            } else {
                String key = m.group(1);
                String spec = m.group(2);
                if (!values.containsKey(key)) {
                    throw new IllegalArgumentException("Missing named format argument: " + key);
                }
                args.add(values.get(key));
                m.appendReplacement(positional, Matcher.quoteReplacement("%" + spec));
            }
        }
        m.appendTail(positional);
        return String.format(locale, positional.toString(), args.toArray());
    }
}
