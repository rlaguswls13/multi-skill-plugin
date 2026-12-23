package com.msp.text.pluralize;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * English noun singular <-> plural converter supporting standard, irregular, and uncountable rules.
 */
public final class EnglishPluralizer {

    private static final Set<String> UNCOUNTABLES = Set.of(
            "equipment", "information", "rice", "money", "species", "series", "fish", "sheep", "deer", "news", "software"
    );

    private static final Map<String, String> IRREGULAR_S2P = Map.ofEntries(
            Map.entry("person", "people"),
            Map.entry("man", "men"),
            Map.entry("woman", "women"),
            Map.entry("child", "children"),
            Map.entry("tooth", "teeth"),
            Map.entry("foot", "feet"),
            Map.entry("mouse", "mice"),
            Map.entry("goose", "geese"),
            Map.entry("ox", "oxen"),
            Map.entry("leaf", "leaves"),
            Map.entry("wolf", "wolves"),
            Map.entry("knife", "knives"),
            Map.entry("life", "lives"),
            Map.entry("analysis", "analyses"),
            Map.entry("index", "indices")
    );

    private static final Map<String, String> IRREGULAR_P2S = new LinkedHashMap<>();

    static {
        IRREGULAR_S2P.forEach((s, p) -> IRREGULAR_P2S.put(p, s));
    }

    private EnglishPluralizer() {
    }

    public static String pluralize(String word) {
        if (word == null || word.isBlank()) return word == null ? "" : word;
        String lower = word.toLowerCase(Locale.ROOT);
        if (UNCOUNTABLES.contains(lower)) return word;
        if (IRREGULAR_S2P.containsKey(lower)) return matchCase(word, IRREGULAR_S2P.get(lower));

        String result;
        if (lower.endsWith("y") && lower.length() > 1 && !isVowel(lower.charAt(lower.length() - 2))) {
            result = lower.substring(0, lower.length() - 1) + "ies";
        } else if (lower.endsWith("s") || lower.endsWith("x") || lower.endsWith("z")
                || lower.endsWith("ch") || lower.endsWith("sh")) {
            result = lower + "es";
        } else {
            result = lower + "s";
        }
        return matchCase(word, result);
    }

    public static String singularize(String word) {
        if (word == null || word.isBlank()) return word == null ? "" : word;
        String lower = word.toLowerCase(Locale.ROOT);
        if (UNCOUNTABLES.contains(lower)) return word;
        if (IRREGULAR_P2S.containsKey(lower)) return matchCase(word, IRREGULAR_P2S.get(lower));

        String result;
        if (lower.endsWith("ies") && lower.length() > 3) {
            result = lower.substring(0, lower.length() - 3) + "y";
        } else if (lower.endsWith("ches") || lower.endsWith("shes") || lower.endsWith("xes")
                || lower.endsWith("zes") || lower.endsWith("sses")) {
            result = lower.substring(0, lower.length() - 2);
        } else if (lower.endsWith("s") && !lower.endsWith("ss") && lower.length() > 1) {
            result = lower.substring(0, lower.length() - 1);
        } else {
            result = lower;
        }
        return matchCase(word, result);
    }

    private static boolean isVowel(char c) {
        return "aeiou".indexOf(c) >= 0;
    }

    private static String matchCase(String original, String target) {
        if (original.equals(original.toUpperCase(Locale.ROOT))) {
            return target.toUpperCase(Locale.ROOT);
        }
        if (Character.isUpperCase(original.charAt(0))) {
            return Character.toUpperCase(target.charAt(0)) + target.substring(1);
        }
        return target;
    }
}
