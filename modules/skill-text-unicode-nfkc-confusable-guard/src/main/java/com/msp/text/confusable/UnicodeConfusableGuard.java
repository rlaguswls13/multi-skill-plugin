package com.msp.text.confusable;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Unicode NFKC normalizer and UTS #39-inspired homoglyph/confusable spoofing guard.
 * <p>
 * Detects Cyrillic, Greek, and special-Latin visual lookalikes (e.g. Cyrillic {@code а}, {@code е},
 * {@code о}, {@code р}, {@code с}, {@code х} embedded inside Latin domains or usernames),
 * computes canonical confusable skeletons for spoofing comparison, and detects mixed-script attacks.
 */
public final class UnicodeConfusableGuard {

    private static final Map<Character, String> CONFUSABLE_MAP = buildConfusableMap();

    private UnicodeConfusableGuard() {
    }

    /**
     * Applies Unicode NFKC normalization to {@code text}.
     */
    public static String normalizeNfkc(String text) {
        Objects.requireNonNull(text, "text must not be null");
        return Normalizer.normalize(text, Normalizer.Form.NFKC);
    }

    /**
     * Computes a canonical confusable skeleton for {@code text}:
     * <ol>
     *   <li>Normalize via NFKC (collapses full-width, ligatures, mathematical alphanumerics, superscripts)</li>
     *   <li>Strip invisible format characters (zero-width spaces, soft hyphens, BOM, BiDi controls)</li>
     *   <li>Map Cyrillic/Greek/special-Latin homoglyphs to their ASCII Latin lookalikes</li>
     *   <li>Re-normalize via NFKC</li>
     * </ol>
     */
    public static String toSkeleton(String text) {
        Objects.requireNonNull(text, "text must not be null");
        if (text.isEmpty()) {
            return "";
        }
        String nfkc = Normalizer.normalize(text, Normalizer.Form.NFKC);
        StringBuilder out = new StringBuilder(nfkc.length());
        for (int i = 0; i < nfkc.length(); i++) {
            char ch = nfkc.charAt(i);
            if (isInvisibleFormat(ch)) {
                continue;
            }
            String mapped = CONFUSABLE_MAP.get(ch);
            if (mapped != null) {
                out.append(mapped);
            } else {
                out.append(ch);
            }
        }
        return Normalizer.normalize(out.toString(), Normalizer.Form.NFKC);
    }

    /**
     * Returns {@code true} if {@code a} and {@code b} produce identical confusable skeletons.
     */
    public static boolean areConfusable(String a, String b) {
        Objects.requireNonNull(a, "a must not be null");
        Objects.requireNonNull(b, "b must not be null");
        return toSkeleton(a).equals(toSkeleton(b));
    }

    /**
     * Returns {@code true} if {@code a} and {@code b} produce identical confusable skeletons
     * ignoring ASCII letter case.
     */
    public static boolean areConfusableIgnoreCase(String a, String b) {
        Objects.requireNonNull(a, "a must not be null");
        Objects.requireNonNull(b, "b must not be null");
        return toSkeleton(a).toLowerCase(Locale.ROOT).equals(toSkeleton(b).toLowerCase(Locale.ROOT));
    }

    /**
     * Returns {@code true} if {@code text} mixes more than one distinct Unicode script
     * (excluding {@code COMMON}, {@code INHERITED}, and {@code UNKNOWN}).
     */
    public static boolean isMixedScript(String text) {
        return analyze(text).mixedScript();
    }

    /**
     * Returns {@code true} if {@code identifier} is safe as a Latin/ASCII identifier:
     * contains no invisible format characters, no confusable lookalikes, and no non-Latin scripts.
     */
    public static boolean isSafeLatinIdentifier(String identifier) {
        Objects.requireNonNull(identifier, "identifier must not be null");
        if (identifier.isEmpty()) {
            return false;
        }
        for (int i = 0; i < identifier.length(); i++) {
            if (isInvisibleFormat(identifier.charAt(i))) {
                return false;
            }
        }
        ConfusableAnalysis analysis = analyze(identifier);
        if (analysis.hasConfusableChars()) {
            return false;
        }
        for (Character.UnicodeScript script : analysis.scripts()) {
            if (script != Character.UnicodeScript.LATIN) {
                return false;
            }
        }
        return true;
    }

    /**
     * Performs a complete NFKC, script, and confusable homoglyph analysis of {@code text}.
     */
    public static ConfusableAnalysis analyze(String text) {
        Objects.requireNonNull(text, "text must not be null");
        String nfkc = Normalizer.normalize(text, Normalizer.Form.NFKC);
        EnumSet<Character.UnicodeScript> scripts = EnumSet.noneOf(Character.UnicodeScript.class);
        List<ConfusableFinding> findings = new ArrayList<>();
        StringBuilder skeletonBuilder = new StringBuilder(nfkc.length());

        for (int i = 0; i < nfkc.length(); i++) {
            char ch = nfkc.charAt(i);
            if (isInvisibleFormat(ch)) {
                continue;
            }
            Character.UnicodeScript script = Character.UnicodeScript.of(ch);
            if (script != Character.UnicodeScript.COMMON
                    && script != Character.UnicodeScript.INHERITED
                    && script != Character.UnicodeScript.UNKNOWN) {
                scripts.add(script);
            }

            String mapped = CONFUSABLE_MAP.get(ch);
            if (mapped != null) {
                findings.add(new ConfusableFinding(i, ch, mapped, script));
                skeletonBuilder.append(mapped);
            } else {
                skeletonBuilder.append(ch);
            }
        }

        String skeleton = Normalizer.normalize(skeletonBuilder.toString(), Normalizer.Form.NFKC);
        boolean mixed = scripts.size() > 1;
        Set<Character.UnicodeScript> immutableScripts = scripts.isEmpty()
                ? Set.of()
                : Collections.unmodifiableSet(scripts);

        return new ConfusableAnalysis(
                text,
                nfkc,
                skeleton,
                immutableScripts,
                mixed,
                !findings.isEmpty(),
                Collections.unmodifiableList(findings)
        );
    }

    private static boolean isInvisibleFormat(char ch) {
        return ch == '\u00AD'
                || ch == '\u200B'
                || ch == '\u200C'
                || ch == '\u200D'
                || ch == '\u200E'
                || ch == '\u200F'
                || (ch >= '\u202A' && ch <= '\u202E')
                || ch == '\u2060'
                || (ch >= '\u2066' && ch <= '\u2069')
                || ch == '\uFEFF';
    }

    private static Map<Character, String> buildConfusableMap() {
        Map<Character, String> m = new HashMap<>();

        // Cyrillic lowercase lookalikes -> Latin lowercase
        m.put('\u0430', "a"); // а
        m.put('\u0435', "e"); // е
        m.put('\u043E', "o"); // о
        m.put('\u0440', "p"); // р
        m.put('\u0441', "c"); // с
        m.put('\u0443', "y"); // у
        m.put('\u0445', "x"); // х
        m.put('\u0455', "s"); // ѕ
        m.put('\u0456', "i"); // і
        m.put('\u0458', "j"); // ј
        m.put('\u04BB', "h"); // һ
        m.put('\u0501', "d"); // ԁ
        m.put('\u051B', "q"); // ԛ
        m.put('\u051D', "w"); // ԝ
        m.put('\u04CF', "l"); // ӏ

        // Cyrillic uppercase lookalikes -> Latin uppercase
        m.put('\u0410', "A"); // А
        m.put('\u0412', "B"); // В
        m.put('\u0415', "E"); // Е
        m.put('\u041A', "K"); // К
        m.put('\u041C', "M"); // М
        m.put('\u041D', "H"); // Н
        m.put('\u041E', "O"); // О
        m.put('\u0420', "P"); // Р
        m.put('\u0421', "C"); // С
        m.put('\u0422', "T"); // Т
        m.put('\u0425', "X"); // Х
        m.put('\u0405', "S"); // Ѕ
        m.put('\u0406', "I"); // І
        m.put('\u0408', "J"); // Ј

        // Greek lowercase lookalikes -> Latin lowercase
        m.put('\u03B1', "a"); // α
        m.put('\u03B2', "b"); // β
        m.put('\u03B5', "e"); // ε
        m.put('\u03B9', "i"); // ι
        m.put('\u03BA', "k"); // κ
        m.put('\u03BD', "v"); // ν
        m.put('\u03BF', "o"); // ο
        m.put('\u03C1', "p"); // ρ
        m.put('\u03C4', "t"); // τ
        m.put('\u03C5', "u"); // υ
        m.put('\u03C7', "x"); // χ

        // Greek uppercase lookalikes -> Latin uppercase
        m.put('\u0391', "A"); // Α
        m.put('\u0392', "B"); // Β
        m.put('\u0395', "E"); // Ε
        m.put('\u0396', "Z"); // Ζ
        m.put('\u0397', "H"); // Η
        m.put('\u0399', "I"); // Ι
        m.put('\u039A', "K"); // Κ
        m.put('\u039C', "M"); // Μ
        m.put('\u039D', "N"); // Ν
        m.put('\u039F', "O"); // Ο
        m.put('\u03A1', "P"); // Ρ
        m.put('\u03A4', "T"); // Τ
        m.put('\u03A5', "Y"); // Υ
        m.put('\u03A7', "X"); // Χ

        // Special Latin / typographic lookalikes
        m.put('\u0131', "i"); // ı (dotless i)
        m.put('\u017F', "s"); // ſ (long s)
        m.put('\u2113', "l"); // ℓ (script small l)
        m.put('\u2010', "-"); // hyphen
        m.put('\u2212', "-"); // minus sign

        return Collections.unmodifiableMap(m);
    }
}
