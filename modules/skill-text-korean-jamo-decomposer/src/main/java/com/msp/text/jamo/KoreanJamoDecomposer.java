package com.msp.text.jamo;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Pure Java 21 Korean Hangul syllable <-> Choseong(초성)/Jungseong(중성)/Jongseong(종성)
 * Jamo decomposer, composer, Choseong extractor, and partial Jamo search matcher.
 */
public final class KoreanJamoDecomposer {

    public static final int HANGUL_SYLLABLE_START = 0xAC00; // '가'
    public static final int HANGUL_SYLLABLE_END = 0xD7A3;   // '힣'

    private static final char[] CHOSEONG = {
            'ㄱ', 'ㄲ', 'ㄴ', 'ㄷ', 'ㄸ', 'ㄹ', 'ㅁ', 'ㅂ', 'ㅃ',
            'ㅅ', 'ㅆ', 'ㅇ', 'ㅈ', 'ㅉ', 'ㅊ', 'ㅋ', 'ㅌ', 'ㅍ', 'ㅎ'
    };

    private static final char[] JUNGSEONG = {
            'ㅏ', 'ㅐ', 'ㅑ', 'ㅒ', 'ㅓ', 'ㅔ', 'ㅕ', 'ㅖ', 'ㅗ', 'ㅘ', 'ㅙ',
            'ㅚ', 'ㅛ', 'ㅜ', 'ㅝ', 'ㅞ', 'ㅟ', 'ㅠ', 'ㅡ', 'ㅢ', 'ㅣ'
    };

    private static final char[] JONGSEONG = {
            '\0', 'ㄱ', 'ㄲ', 'ㄳ', 'ㄴ', 'ㄵ', 'ㄶ', 'ㄷ', 'ㄹ', 'ㄺ', 'ㄻ', 'ㄼ', 'ㄽ', 'ㄾ',
            'ㄿ', 'ㅀ', 'ㅁ', 'ㅂ', 'ㅄ', 'ㅅ', 'ㅆ', 'ㅇ', 'ㅈ', 'ㅊ', 'ㅋ', 'ㅌ', 'ㅍ', 'ㅎ'
    };

    private static final Map<Character, Integer> CHOSEONG_INDEX = new HashMap<>();
    private static final Map<Character, Integer> JUNGSEONG_INDEX = new HashMap<>();
    private static final Map<Character, Integer> JONGSEONG_INDEX = new HashMap<>();

    private static final Map<Character, String> COMPOUND_JUNGSEONG_DECOMPOSE = Map.of(
            'ㅘ', "ㅗㅏ",
            'ㅙ', "ㅗㅐ",
            'ㅚ', "ㅗㅣ",
            'ㅝ', "ㅜㅓ",
            'ㅞ', "ㅜㅔ",
            'ㅟ', "ㅜㅣ",
            'ㅢ', "ㅡㅣ"
    );

    private static final Map<String, Character> COMPOUND_JUNGSEONG_COMPOSE = new HashMap<>();

    private static final Map<Character, String> COMPOUND_JONGSEONG_DECOMPOSE = Map.ofEntries(
            Map.entry('ㄳ', "ㄱㅅ"),
            Map.entry('ㄵ', "ㄴㅈ"),
            Map.entry('ㄶ', "ㄴㅎ"),
            Map.entry('ㄺ', "ㄹㄱ"),
            Map.entry('ㄻ', "ㄹㅁ"),
            Map.entry('ㄼ', "ㄹㅂ"),
            Map.entry('ㄽ', "ㄹㅅ"),
            Map.entry('ㄾ', "ㄹㅌ"),
            Map.entry('ㄿ', "ㄹㅍ"),
            Map.entry('ㅀ', "ㄹㅎ"),
            Map.entry('ㅄ', "ㅂㅅ")
    );

    private static final Map<String, Character> COMPOUND_JONGSEONG_COMPOSE = new HashMap<>();

    static {
        for (int i = 0; i < CHOSEONG.length; i++) {
            CHOSEONG_INDEX.put(CHOSEONG[i], i);
        }
        for (int i = 0; i < JUNGSEONG.length; i++) {
            JUNGSEONG_INDEX.put(JUNGSEONG[i], i);
        }
        for (int i = 1; i < JONGSEONG.length; i++) {
            JONGSEONG_INDEX.put(JONGSEONG[i], i);
        }
        COMPOUND_JUNGSEONG_DECOMPOSE.forEach((k, v) -> COMPOUND_JUNGSEONG_COMPOSE.put(v, k));
        COMPOUND_JONGSEONG_DECOMPOSE.forEach((k, v) -> COMPOUND_JONGSEONG_COMPOSE.put(v, k));
    }

    private KoreanJamoDecomposer() {
    }

    public static boolean isHangulSyllable(char ch) {
        return ch >= HANGUL_SYLLABLE_START && ch <= HANGUL_SYLLABLE_END;
    }

    public static boolean isChoseong(char ch) {
        return CHOSEONG_INDEX.containsKey(ch);
    }

    public static boolean isJungseong(char ch) {
        return JUNGSEONG_INDEX.containsKey(ch);
    }

    public static boolean isJongseong(char ch) {
        return JONGSEONG_INDEX.containsKey(ch);
    }

    /**
     * Decomposes a single Hangul syllable into its Choseong, Jungseong, and optional Jongseong.
     */
    public static Optional<JamoSyllable> decomposeSyllable(char ch) {
        if (!isHangulSyllable(ch)) {
            return Optional.empty();
        }
        int offset = ch - HANGUL_SYLLABLE_START;
        int cho = offset / (21 * 28);
        int jung = (offset % (21 * 28)) / 28;
        int jong = offset % 28;
        return Optional.of(new JamoSyllable(CHOSEONG[cho], JUNGSEONG[jung], JONGSEONG[jong]));
    }

    /**
     * Composes a single Hangul syllable from Choseong, Jungseong, and optional Jongseong ({@code '\0'} for none).
     */
    public static char composeSyllable(char choseong, char jungseong, char jongseong) {
        Integer choIdx = CHOSEONG_INDEX.get(choseong);
        if (choIdx == null) {
            throw new IllegalArgumentException("Invalid Choseong: " + choseong);
        }
        Integer jungIdx = JUNGSEONG_INDEX.get(jungseong);
        if (jungIdx == null) {
            throw new IllegalArgumentException("Invalid Jungseong: " + jungseong);
        }
        int jongIdx = 0;
        if (jongseong != '\0') {
            Integer idx = JONGSEONG_INDEX.get(jongseong);
            if (idx == null) {
                throw new IllegalArgumentException("Invalid Jongseong: " + jongseong);
            }
            jongIdx = idx;
        }
        return (char) (HANGUL_SYLLABLE_START + (choIdx * 21 * 28) + (jungIdx * 28) + jongIdx);
    }

    /**
     * Decomposes all Hangul syllables in {@code text} into Choseong/Jungseong/Jongseong Jamo.
     * Non-Hangul characters are preserved as-is.
     */
    public static String decompose(String text) {
        requireNonNull(text, "text");
        StringBuilder sb = new StringBuilder(text.length() * 3);
        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            if (isHangulSyllable(ch)) {
                int offset = ch - HANGUL_SYLLABLE_START;
                sb.append(CHOSEONG[offset / (21 * 28)]);
                sb.append(JUNGSEONG[(offset % (21 * 28)) / 28]);
                int jong = offset % 28;
                if (jong != 0) {
                    sb.append(JONGSEONG[jong]);
                }
            } else {
                sb.append(ch);
            }
        }
        return sb.toString();
    }

    /**
     * Decomposes all Hangul syllables and further splits compound vowels (e.g. {@code ㅘ -> ㅗㅏ})
     * and compound final consonants (e.g. {@code ㄺ -> ㄹㄱ}) for fine-grained IME prefix matching.
     */
    public static String decomposeFully(String text) {
        requireNonNull(text, "text");
        String basic = decompose(text);
        StringBuilder sb = new StringBuilder(basic.length() + 16);
        for (int i = 0; i < basic.length(); i++) {
            char ch = basic.charAt(i);
            String expandedVowel = COMPOUND_JUNGSEONG_DECOMPOSE.get(ch);
            if (expandedVowel != null) {
                sb.append(expandedVowel);
                continue;
            }
            String expandedJong = COMPOUND_JONGSEONG_DECOMPOSE.get(ch);
            if (expandedJong != null) {
                sb.append(expandedJong);
                continue;
            }
            sb.append(ch);
        }
        return sb.toString();
    }

    /**
     * Composes a stream of Hangul Jamo characters back into Hangul syllables.
     * Handles compound vowels ({@code ㅗ + ㅏ -> ㅘ}), compound final consonants ({@code ㄹ + ㄱ -> ㄺ}),
     * and automatic resyllabification when a vowel follows a final consonant ({@code ㅎㅏㄴㅏ -> 하나},
     * {@code ㄷㅏㄹㄱㅣ -> 달기}). Non-Jamo characters are preserved as-is.
     */
    public static String compose(String jamoText) {
        requireNonNull(jamoText, "jamoText");
        StringBuilder result = new StringBuilder(jamoText.length());
        char cho = '\0';
        char jung = '\0';
        char jong = '\0';

        for (int i = 0; i < jamoText.length(); i++) {
            char ch = jamoText.charAt(i);

            if (isJungseong(ch)) {
                if (cho == '\0') {
                    // Standalone vowel with no preceding consonant
                    result.append(ch);
                } else if (jung == '\0') {
                    // Attach vowel to current Choseong
                    jung = ch;
                } else if (jong == '\0') {
                    // Try forming a compound vowel (e.g. ㅗ + ㅏ -> ㅘ)
                    Character combined = COMPOUND_JUNGSEONG_COMPOSE.get("" + jung + ch);
                    if (combined != null) {
                        jung = combined;
                    } else {
                        result.append(composeSyllable(cho, jung, '\0'));
                        cho = '\0';
                        jung = '\0';
                        result.append(ch);
                    }
                } else {
                    // A vowel follows a Jongseong: shift the trailing consonant to become next Choseong
                    String splitJong = COMPOUND_JONGSEONG_DECOMPOSE.get(jong);
                    if (splitJong != null) {
                        result.append(composeSyllable(cho, jung, splitJong.charAt(0)));
                        cho = splitJong.charAt(1);
                        jung = ch;
                        jong = '\0';
                    } else if (isChoseong(jong)) {
                        result.append(composeSyllable(cho, jung, '\0'));
                        cho = jong;
                        jung = ch;
                        jong = '\0';
                    } else {
                        result.append(composeSyllable(cho, jung, jong));
                        cho = '\0';
                        jung = '\0';
                        jong = '\0';
                        result.append(ch);
                    }
                }
            } else if (isChoseong(ch) || isJongseong(ch)) {
                if (cho == '\0') {
                    if (isChoseong(ch)) {
                        cho = ch;
                    } else {
                        result.append(ch);
                    }
                } else if (jung == '\0') {
                    // Two consonants in a row without a vowel
                    result.append(cho);
                    if (isChoseong(ch)) {
                        cho = ch;
                    } else {
                        cho = '\0';
                        result.append(ch);
                    }
                } else if (jong == '\0') {
                    if (isJongseong(ch)) {
                        jong = ch;
                    } else {
                        // Consonant that cannot be a Jongseong (e.g. ㄸ, ㅃ, ㅉ) starts a new syllable
                        result.append(composeSyllable(cho, jung, '\0'));
                        cho = ch;
                        jung = '\0';
                    }
                } else {
                    // Already have a Jongseong: try compound Jongseong (e.g. ㄹ + ㄱ -> ㄺ)
                    Character combinedJong = COMPOUND_JONGSEONG_COMPOSE.get("" + jong + ch);
                    if (combinedJong != null) {
                        jong = combinedJong;
                    } else {
                        result.append(composeSyllable(cho, jung, jong));
                        jung = '\0';
                        jong = '\0';
                        if (isChoseong(ch)) {
                            cho = ch;
                        } else {
                            cho = '\0';
                            result.append(ch);
                        }
                    }
                }
            } else {
                // Non-Jamo character flushes any pending syllable
                flushPending(result, cho, jung, jong);
                cho = '\0';
                jung = '\0';
                jong = '\0';
                result.append(ch);
            }
        }

        flushPending(result, cho, jung, jong);
        return result.toString();
    }

    private static void flushPending(StringBuilder out, char cho, char jung, char jong) {
        if (cho != '\0' && jung != '\0') {
            out.append(composeSyllable(cho, jung, jong));
        } else if (cho != '\0') {
            out.append(cho);
        }
    }

    /**
     * Extracts Choseong (initial consonants) from all Hangul syllables in {@code text}.
     * Non-Hangul characters are preserved as-is.
     */
    public static String extractChoseong(String text) {
        requireNonNull(text, "text");
        StringBuilder sb = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            if (isHangulSyllable(ch)) {
                int choIdx = (ch - HANGUL_SYLLABLE_START) / (21 * 28);
                sb.append(CHOSEONG[choIdx]);
            } else {
                sb.append(ch);
            }
        }
        return sb.toString();
    }

    /**
     * Matches {@code target} against {@code query} supporting:
     * <ul>
     *   <li>Choseong-only search (e.g. {@code "대한민국"} matches {@code "ㄷㅎ"})</li>
     *   <li>Partial IME Jamo typing (e.g. {@code "한글검색"} matches {@code "한글ㄱ"} or {@code "ㅎㅏㄴㄱ"})</li>
     *   <li>Compound Jamo prefix matching (e.g. {@code "닭볶음탕"} matches {@code "달"}, {@code "사과"} matches {@code "사고"})</li>
     *   <li>Case-insensitive ASCII substring matching</li>
     * </ul>
     */
    public static boolean matchesPartialJamo(String target, String query) {
        requireNonNull(target, "target");
        requireNonNull(query, "query");
        if (query.isEmpty()) {
            return true;
        }
        if (target.isEmpty()) {
            return false;
        }

        String lowerTarget = target.toLowerCase(Locale.ROOT);
        String lowerQuery = query.toLowerCase(Locale.ROOT);

        // 1. Direct substring match
        if (lowerTarget.contains(lowerQuery)) {
            return true;
        }

        // 2. Choseong-only search (e.g. "ㄷㅎㅁㄱ" or "ㄷㅎ")
        if (isChoseongQuery(lowerQuery)) {
            if (extractChoseong(lowerTarget).contains(lowerQuery)) {
                return true;
            }
        }

        // 3. Full Jamo subsequence / prefix match (handles IME mid-typing like "한글ㄱ", "달" in "닭", "사고" in "사과")
        String decomposedTarget = decomposeFully(lowerTarget);
        String decomposedQuery = decomposeFully(lowerQuery);
        return decomposedTarget.contains(decomposedQuery);
    }

    private static boolean isChoseongQuery(String query) {
        boolean hasChoseong = false;
        for (int i = 0; i < query.length(); i++) {
            char ch = query.charAt(i);
            if (isHangulSyllable(ch) || isJungseong(ch)) {
                return false;
            }
            if (isChoseong(ch)) {
                hasChoseong = true;
            }
        }
        return hasChoseong;
    }

    private static void requireNonNull(String value, String name) {
        if (value == null) {
            throw new IllegalArgumentException(name + " must not be null");
        }
    }
}
