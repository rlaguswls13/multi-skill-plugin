package com.msp.text.langdetect;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class LanguageTrigramDetectorTest {

    @Test
    void detectsCjkAndKoreanScripts() {
        assertEquals("ko", LanguageTrigramDetector.detect("안녕하세요 멀티 스킬 플러그인입니다").languageCode());
        assertEquals("ja", LanguageTrigramDetector.detect("こんにちは世界テストです").languageCode());
        assertEquals("zh", LanguageTrigramDetector.detect("你好世界这是中文测试").languageCode());
    }

    @Test
    void distinguishesEuropeanLanguagesByTrigrams() {
        assertEquals("en", LanguageTrigramDetector.detect("The quick brown fox is running for the forest and the river").languageCode());
        assertEquals("de", LanguageTrigramDetector.detect("Der schnelle Fuchs und die Entwicklung der Software mit Sicherheit").languageCode());
        assertEquals("fr", LanguageTrigramDetector.detect("Les utilisateurs peuvent utiliser une plateforme pour les donnees").languageCode());
    }

    @Test
    void returnsUndeterminedForEmptyOrSymbolsOnly() {
        assertEquals("und", LanguageTrigramDetector.detect("   ").languageCode());
        assertEquals("und", LanguageTrigramDetector.detect("12345 !@#").languageCode());
    }
}
