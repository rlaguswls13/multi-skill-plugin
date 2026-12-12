package com.msp.text.qwertytypo;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Bidirectional Korean 2-beolsik QWERTY &lt;-&gt; Hangul typo converter.
 * <p>
 * Converts mistakenly typed English QWERTY strings into Korean Hangul syllables
 * (e.g. {@code "gksrmf"} -&gt; {@code "한글"}, {@code "dkssudgktpdy"} -&gt; {@code "안녕하세요"})
 * and Korean Hangul text typed with Korean IME active back into QWERTY
 * (e.g. {@code "ㅗ디ㅣㅐ"} -&gt; {@code "hello"}).
 * Supports shift double consonants ({@code Q/W/E/R/T}), shift vowels ({@code O/P}),
 * compound vowels (겹모음), and compound jongseong (겹받침) with automatic syllable splitting.
 */
public final class KoreanQwertyTypoFixer {

    private static final int HANGUL_BASE = 0xAC00;
    private static final int HANGUL_END = 0xD7A3;

    private static final char[] CHOSEONG = {
            'ㄱ', 'ㄲ', 'ㄴ', 'ㄷ', 'ㄸ', 'ㄹ', 'ㅁ', 'ㅂ', 'ㅃ',
            'ㅅ', 'ㅆ', 'ㅇ', 'ㅈ', 'ㅉ', 'ㅊ', 'ㅋ', 'ㅌ', 'ㅍ', 'ㅎ'
    };

    private static final char[] JUNGSEONG = {
            'ㅏ', 'ㅐ', 'ㅑ', 'ㅒ', 'ㅓ', 'ㅔ', 'ㅕ', 'ㅖ', 'ㅗ', 'ㅘ', 'ㅙ',
            'ㅚ', 'ㅛ', 'ㅜ', 'ㅝ', 'ㅞ', 'ㅟ', 'ㅠ', 'ㅡ', 'ㅢ', 'ㅣ'
    };

    private static final char[] JONGSEONG = {
            '\0', 'ㄱ', 'ㄲ', 'ㄳ', 'ㄴ', 'ㄵ', 'ㄶ', 'ㄷ', 'ㄹ', 'ㄺ', 'ㄻ',
            'ㄼ', 'ㄽ', 'ㄾ', 'ㄿ', 'ㅀ', 'ㅁ', 'ㅂ', 'ㅄ', 'ㅅ', 'ㅆ', 'ㅇ',
            'ㅈ', 'ㅊ', 'ㅋ', 'ㅌ', 'ㅍ', 'ㅎ'
    };

    private static final String[] CHOSEONG_TO_QWERTY = {
            "r", "R", "s", "e", "E", "f", "a", "q", "Q",
            "t", "T", "d", "w", "W", "c", "z", "x", "v", "g"
    };

    private static final String[] JUNGSEONG_TO_QWERTY = {
            "k", "o", "i", "O", "j", "p", "u", "P", "h", "hk", "ho",
            "hl", "y", "n", "nj", "np", "nl", "b", "m", "ml", "l"
    };

    private static final String[] JONGSEONG_TO_QWERTY = {
            "", "r", "R", "rt", "s", "sw", "sg", "e", "f", "fr", "fa",
            "fq", "ft", "fx", "fv", "fg", "a", "q", "qt", "t", "T", "d",
            "w", "c", "z", "x", "v", "g"
    };

    private static final Map<Character, Character> QWERTY_TO_JAMO = new HashMap<>();
    private static final Map<Character, String> JAMO_TO_QWERTY = new HashMap<>();
    private static final Map<Character, Integer> CHO_INDEX = new HashMap<>();
    private static final Map<Character, Integer> JUNG_INDEX = new HashMap<>();
    private static final Map<Character, Integer> JONG_INDEX = new HashMap<>();
    private static final Map<Integer, Integer> COMPOUND_JUNG = new HashMap<>();
    private static final Map<Integer, Integer> COMPOUND_JONG = new HashMap<>();
    private static final Map<Integer, int[]> SPLIT_JONG = new HashMap<>();

    static {
        for (int i = 0; i < CHOSEONG.length; i++) {
            CHO_INDEX.put(CHOSEONG[i], i);
            JAMO_TO_QWERTY.put(CHOSEONG[i], CHOSEONG_TO_QWERTY[i]);
        }
        for (int i = 0; i < JUNGSEONG.length; i++) {
            JUNG_INDEX.put(JUNGSEONG[i], i);
            JAMO_TO_QWERTY.put(JUNGSEONG[i], JUNGSEONG_TO_QWERTY[i]);
        }
        for (int i = 1; i < JONGSEONG.length; i++) {
            JONG_INDEX.put(JONGSEONG[i], i);
            JAMO_TO_QWERTY.putIfAbsent(JONGSEONG[i], JONGSEONG_TO_QWERTY[i]);
        }

        // Standard 2-beolsik key mappings
        String lowerKeys = "rsefaqtdwczxvgkoi jpu hynbml".replace(" ", "");
        char[] lowerJamo = {
                'ㄱ', 'ㄴ', 'ㄷ', 'ㄹ', 'ㅁ', 'ㅂ', 'ㅅ', 'ㅇ', 'ㅈ', 'ㅊ', 'ㅋ', 'ㅌ', 'ㅍ', 'ㅎ',
                'ㅏ', 'ㅐ', 'ㅑ', 'ㅓ', 'ㅔ', 'ㅕ', 'ㅗ', 'ㅛ', 'ㅜ', 'ㅠ', 'ㅡ', 'ㅣ'
        };
        for (int i = 0; i < lowerKeys.length(); i++) {
            char key = lowerKeys.charAt(i);
            char jamo = lowerJamo[i];
            QWERTY_TO_JAMO.put(key, jamo);
            // Non-shift-distinct uppercase keys fall back to the same Jamo (matches real 2-beolsik IME)
            QWERTY_TO_JAMO.put(Character.toUpperCase(key), jamo);
        }
        // Shift-distinct keys (double consonants and shifted vowels)
        QWERTY_TO_JAMO.put('Q', 'ㅃ');
        QWERTY_TO_JAMO.put('W', 'ㅉ');
        QWERTY_TO_JAMO.put('E', 'ㄸ');
        QWERTY_TO_JAMO.put('R', 'ㄲ');
        QWERTY_TO_JAMO.put('T', 'ㅆ');
        QWERTY_TO_JAMO.put('O', 'ㅒ');
        QWERTY_TO_JAMO.put('P', 'ㅖ');

        // Compound vowels (jung1, jung2) -> combined jung index
        putCompoundJung('ㅗ', 'ㅏ', 'ㅘ');
        putCompoundJung('ㅗ', 'ㅐ', 'ㅙ');
        putCompoundJung('ㅗ', 'ㅣ', 'ㅚ');
        putCompoundJung('ㅜ', 'ㅓ', 'ㅝ');
        putCompoundJung('ㅜ', 'ㅔ', 'ㅞ');
        putCompoundJung('ㅜ', 'ㅣ', 'ㅟ');
        putCompoundJung('ㅡ', 'ㅣ', 'ㅢ');

        // Compound jongseong (jong1, cho2) -> combined jong index
        putCompoundJong('ㄱ', 'ㅅ', 'ㄳ');
        putCompoundJong('ㄴ', 'ㅈ', 'ㄵ');
        putCompoundJong('ㄴ', 'ㅎ', 'ㄶ');
        putCompoundJong('ㄹ', 'ㄱ', 'ㄺ');
        putCompoundJong('ㄹ', 'ㅁ', 'ㄻ');
        putCompoundJong('ㄹ', 'ㅂ', 'ㄼ');
        putCompoundJong('ㄹ', 'ㅅ', 'ㄽ');
        putCompoundJong('ㄹ', 'ㅌ', 'ㄾ');
        putCompoundJong('ㄹ', 'ㅍ', 'ㄿ');
        putCompoundJong('ㄹ', 'ㅎ', 'ㅀ');
        putCompoundJong('ㅂ', 'ㅅ', 'ㅄ');
    }

    private KoreanQwertyTypoFixer() {
    }

    private static void putCompoundJung(char first, char second, char combined) {
        int j1 = JUNG_INDEX.get(first);
        int j2 = JUNG_INDEX.get(second);
        int jc = JUNG_INDEX.get(combined);
        COMPOUND_JUNG.put((j1 << 8) | j2, jc);
    }

    private static void putCompoundJong(char first, char second, char combined) {
        int jong1 = JONG_INDEX.get(first);
        int cho2 = CHO_INDEX.get(second);
        int combinedJong = JONG_INDEX.get(combined);
        COMPOUND_JONG.put((jong1 << 8) | cho2, combinedJong);
        SPLIT_JONG.put(combinedJong, new int[]{jong1, cho2});
    }

    /**
     * Converts a 2-beolsik QWERTY string into composed Korean Hangul text.
     * Non-QWERTY characters (digits, spaces, punctuation, existing Hangul) are preserved in place.
     */
    public static String qwertyToHangul(String qwerty) {
        Objects.requireNonNull(qwerty, "qwerty must not be null");
        if (qwerty.isEmpty()) {
            return "";
        }

        StringBuilder out = new StringBuilder(qwerty.length());
        int cho = -1;
        int jung = -1;
        int jong = 0;

        for (int i = 0; i < qwerty.length(); i++) {
            char ch = qwerty.charAt(i);
            Character mapped = QWERTY_TO_JAMO.get(ch);
            if (mapped == null) {
                flush(out, cho, jung, jong);
                cho = -1;
                jung = -1;
                jong = 0;
                out.append(ch);
                continue;
            }

            char jamo = mapped;
            Integer choIdx = CHO_INDEX.get(jamo);
            if (choIdx != null) {
                // Consonant
                if (cho == -1) {
                    if (jung != -1) {
                        out.append(JUNGSEONG[jung]);
                        jung = -1;
                    }
                    cho = choIdx;
                } else if (jung == -1) {
                    out.append(CHOSEONG[cho]);
                    cho = choIdx;
                } else if (jong == 0) {
                    Integer jongIdx = JONG_INDEX.get(jamo);
                    if (jongIdx != null) {
                        jong = jongIdx;
                    } else {
                        flush(out, cho, jung, 0);
                        cho = choIdx;
                        jung = -1;
                    }
                } else {
                    Integer combinedJong = COMPOUND_JONG.get((jong << 8) | choIdx);
                    if (combinedJong != null) {
                        jong = combinedJong;
                    } else {
                        flush(out, cho, jung, jong);
                        cho = choIdx;
                        jung = -1;
                        jong = 0;
                    }
                }
            } else {
                // Vowel
                int jungIdx = JUNG_INDEX.get(jamo);
                if (cho == -1) {
                    if (jung != -1) {
                        Integer combinedJung = COMPOUND_JUNG.get((jung << 8) | jungIdx);
                        if (combinedJung != null) {
                            jung = combinedJung;
                        } else {
                            out.append(JUNGSEONG[jung]);
                            jung = jungIdx;
                        }
                    } else {
                        jung = jungIdx;
                    }
                } else if (jung == -1) {
                    jung = jungIdx;
                } else if (jong == 0) {
                    Integer combinedJung = COMPOUND_JUNG.get((jung << 8) | jungIdx);
                    if (combinedJung != null) {
                        jung = combinedJung;
                    } else {
                        flush(out, cho, jung, 0);
                        cho = -1;
                        jung = jungIdx;
                    }
                } else {
                    // Split jongseong into previous syllable's jong + next syllable's cho
                    int[] split = SPLIT_JONG.get(jong);
                    if (split != null) {
                        flush(out, cho, jung, split[0]);
                        cho = split[1];
                    } else {
                        flush(out, cho, jung, 0);
                        cho = CHO_INDEX.get(JONGSEONG[jong]);
                    }
                    jung = jungIdx;
                    jong = 0;
                }
            }
        }

        flush(out, cho, jung, jong);
        return out.toString();
    }

    /**
     * Converts Korean Hangul syllables and compatibility Jamo back into 2-beolsik QWERTY keystrokes.
     * Non-Hangul characters are preserved as-is.
     */
    public static String hangulToQwerty(String hangul) {
        Objects.requireNonNull(hangul, "hangul must not be null");
        if (hangul.isEmpty()) {
            return "";
        }

        StringBuilder out = new StringBuilder(hangul.length() * 2);
        for (int i = 0; i < hangul.length(); i++) {
            char ch = hangul.charAt(i);
            if (ch >= HANGUL_BASE && ch <= HANGUL_END) {
                int syllableIndex = ch - HANGUL_BASE;
                int cho = syllableIndex / (21 * 28);
                int jung = (syllableIndex % (21 * 28)) / 28;
                int jong = syllableIndex % 28;
                out.append(CHOSEONG_TO_QWERTY[cho]);
                out.append(JUNGSEONG_TO_QWERTY[jung]);
                if (jong > 0) {
                    out.append(JONGSEONG_TO_QWERTY[jong]);
                }
            } else {
                String qwerty = JAMO_TO_QWERTY.get(ch);
                if (qwerty != null) {
                    out.append(qwerty);
                } else {
                    out.append(ch);
                }
            }
        }
        return out.toString();
    }

    /**
     * Returns {@code true} if the input contains ASCII letters that form valid composed Hangul
     * syllables (with at least one complete syllable) when converted from QWERTY.
     */
    public static boolean containsConvertibleQwerty(String input) {
        Objects.requireNonNull(input, "input must not be null");
        String converted = qwertyToHangul(input);
        for (int i = 0; i < converted.length(); i++) {
            char ch = converted.charAt(i);
            if (ch >= HANGUL_BASE && ch <= HANGUL_END) {
                return true;
            }
        }
        return false;
    }

    private static void flush(StringBuilder out, int cho, int jung, int jong) {
        if (cho != -1 && jung != -1) {
            out.append((char) (HANGUL_BASE + (cho * 21 + jung) * 28 + jong));
        } else if (cho != -1) {
            out.append(CHOSEONG[cho]);
        } else if (jung != -1) {
            out.append(JUNGSEONG[jung]);
        }
    }
}
