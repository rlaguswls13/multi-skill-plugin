package com.msp.text.langdetect;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Pure Java lightweight language detector combining Unicode script ratios (KO/JA/ZH)
 * and character trigram profile scoring (EN/ES/FR/DE).
 */
public final class LanguageTrigramDetector {

    public record DetectionResult(String languageCode, double confidence) {}

    private static final Map<String, Set<String>> LATIN_PROFILES = Map.of(
            "en", Set.of("the", "and", "ing", "ion", "ent", "for", "tha", "her", "hat", "his", "ere", "ter", "you", "ith"),
            "es", Set.of("que", "los", "las", "con", "por", "par", "una", "est", "ent", "ion", "ado", "del", "com", "ara"),
            "fr", Set.of("les", "des", "que", "ent", "ion", "our", "dan", "une", "est", "pou", "par", "ait", "pas", "ont"),
            "de", Set.of("der", "die", "und", "den", "ein", "sch", "ich", "cht", "ung", "gen", "ver", "ber", "das", "mit")
    );

    private LanguageTrigramDetector() {
    }

    public static DetectionResult detect(String text) {
        if (text == null || text.isBlank()) {
            return new DetectionResult("und", 0.0);
        }
        int hangul = 0, hiraganaKatakana = 0, cjk = 0, latin = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if ((c >= 0xAC00 && c <= 0xD7A3) || (c >= 0x1100 && c <= 0x11FF) || (c >= 0x3130 && c <= 0x318F)) {
                hangul++;
            } else if ((c >= 0x3040 && c <= 0x30FF)) {
                hiraganaKatakana++;
            } else if (c >= 0x4E00 && c <= 0x9FFF) {
                cjk++;
            } else if ((c >= 'A' && c <= 'Z') || (c >= 'a' && c <= 'z') || (c >= 0x00C0 && c <= 0x024F)) {
                latin++;
            }
        }
        int total = hangul + hiraganaKatakana + cjk + latin;
        if (total == 0) {
            return new DetectionResult("und", 0.0);
        }
        if (hangul > 0 && (double) hangul / total >= 0.2) {
            return new DetectionResult("ko", Math.min(1.0, (double) hangul / total + 0.2));
        }
        if (hiraganaKatakana > 0) {
            return new DetectionResult("ja", Math.min(1.0, (double) (hiraganaKatakana + cjk) / total));
        }
        if (cjk > 0 && cjk >= latin) {
            return new DetectionResult("zh", Math.min(1.0, (double) cjk / total));
        }

        String norm = text.toLowerCase(Locale.ROOT).replaceAll("[^a-z]+", " ").trim();
        Map<String, Integer> scores = new LinkedHashMap<>();
        int totalHits = 0;
        for (String lang : List.of("en", "es", "fr", "de")) {
            scores.put(lang, 0);
        }
        for (int i = 0; i + 3 <= norm.length(); i++) {
            String tri = norm.substring(i, i + 3);
            for (var entry : LATIN_PROFILES.entrySet()) {
                if (entry.getValue().contains(tri)) {
                    scores.merge(entry.getKey(), 1, Integer::sum);
                    totalHits++;
                }
            }
        }
        String bestLang = "en";
        int bestScore = -1;
        for (var e : scores.entrySet()) {
            if (e.getValue() > bestScore) {
                bestScore = e.getValue();
                bestLang = e.getKey();
            }
        }
        double conf = totalHits == 0 ? 0.25 : (double) bestScore / totalHits;
        return new DetectionResult(bestLang, conf);
    }
}
