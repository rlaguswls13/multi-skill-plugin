package com.msp.text.readability;

import java.util.Locale;

/**
 * Pure Java English Readability Score Analyzer.
 * Computes Flesch Reading Ease, Flesch-Kincaid Grade Level, and Automated Readability Index (ARI).
 */
public final class ReadabilityScoreAnalyzer {

    public record ReadabilityMetrics(
            int sentenceCount,
            int wordCount,
            int syllableCount,
            double fleschReadingEase,
            double fleschKincaidGrade,
            double automatedReadabilityIndex
    ) {}

    private ReadabilityScoreAnalyzer() {
    }

    public static ReadabilityMetrics analyze(String text) {
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException("text must not be blank");
        }
        String[] rawSentences = text.trim().split("[.!?]+");
        int sentences = 0;
        for (String s : rawSentences) {
            if (!s.isBlank()) sentences++;
        }
        sentences = Math.max(1, sentences);

        int words = 0;
        int syllables = 0;
        int characters = 0;
        for (String tok : text.trim().split("\\s+")) {
            String clean = tok.replaceAll("[^a-zA-Z0-9]", "");
            if (clean.isEmpty()) continue;
            words++;
            characters += clean.length();
            syllables += countSyllables(clean);
        }
        if (words == 0) {
            throw new IllegalArgumentException("text contains no words");
        }

        double wordsPerSentence = (double) words / sentences;
        double syllablesPerWord = (double) syllables / words;
        double charsPerWord = (double) characters / words;

        double fre = 206.835 - 1.015 * wordsPerSentence - 84.6 * syllablesPerWord;
        double fkGrade = 0.39 * wordsPerSentence + 11.8 * syllablesPerWord - 15.59;
        double ari = 4.71 * charsPerWord + 0.5 * wordsPerSentence - 21.43;

        return new ReadabilityMetrics(sentences, words, syllables, fre, fkGrade, ari);
    }

    public static int countSyllables(String word) {
        String w = word.toLowerCase(Locale.ROOT).replaceAll("[^a-z]", "");
        if (w.isEmpty()) return 1;
        if (w.length() <= 3) return 1;
        w = w.replaceAll("(?:[^laeiouy]es|ed|[^laeiouy]e)$", "");
        w = w.replaceAll("^y", "");
        int count = 0;
        boolean prevVowel = false;
        for (int i = 0; i < w.length(); i++) {
            boolean vowel = "aeiouy".indexOf(w.charAt(i)) >= 0;
            if (vowel && !prevVowel) {
                count++;
            }
            prevVowel = vowel;
        }
        return Math.max(1, count);
    }
}
