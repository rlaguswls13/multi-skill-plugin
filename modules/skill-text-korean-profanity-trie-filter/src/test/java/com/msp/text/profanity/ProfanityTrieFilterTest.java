package com.msp.text.profanity;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ProfanityTrieFilterTest {

    @Test
    void detectsDirectAndObfuscatedKoreanAndEnglishBannedWords() {
        ProfanityTrieFilter filter = ProfanityTrieFilter.of(List.of("불법도박", "스팸", "badword"));

        String input = "안전한 불.법12도*박 및 스   팸 그리고 B-a.d_W0o!r#d 테스트";
        // Note: "B-a.d_W0o!r#d" has '0' (digit skipped) -> matches "badword"
        assertTrue(filter.containsProfanity(input));

        List<ProfanityMatch> matches = filter.findMatches(input);
        assertEquals(3, matches.size());
        assertEquals("불법도박", matches.get(0).matchedWord());
        assertEquals("불.법12도*박", matches.get(0).matchedText());
        assertEquals(4, matches.get(0).start());
        assertEquals(12, matches.get(0).end());

        assertEquals("스팸", matches.get(1).matchedWord());
        assertEquals("스   팸", matches.get(1).matchedText());

        assertEquals("badword", matches.get(2).matchedWord());
        assertEquals("B-a.d_W0o!r#d", matches.get(2).matchedText());
    }

    @Test
    void masksMatchedSpansWithDefaultAndCustomMaskCharacters() {
        ProfanityTrieFilter filter = ProfanityTrieFilter.builder()
                .addWords(List.of("불법도박", "바보"))
                .defaultMaskChar('*')
                .build();

        assertEquals("여기는 ******** 금지, ** 아님", filter.mask("여기는 불.법12도*박 금지, 바보 아님"));
        assertEquals("여기는 ######## 금지, ## 아님", filter.mask("여기는 불.법12도*박 금지, 바보 아님", '#'));
    }

    @Test
    void prefersLongestMatchWhenPrefixAndLongerWordBothExist() {
        ProfanityTrieFilter filter = ProfanityTrieFilter.of(List.of("바보", "바보야"));
        List<ProfanityMatch> matches = filter.findMatches("너는 바.보.야 정말");
        assertEquals(1, matches.size());
        assertEquals("바보야", matches.get(0).matchedWord());
        assertEquals("바.보.야", matches.get(0).matchedText());
    }

    @Test
    void respectsAllowListToPreventFalsePositives() {
        ProfanityTrieFilter filter = ProfanityTrieFilter.builder()
                .addWord("스팸")
                .allowWord("스팸차단")
                .build();

        assertFalse(filter.containsProfanity("스팸차단 기능을 활성화했습니다."));
        assertTrue(filter.containsProfanity("스팸차단 외의 스.팸 문자"));
        assertEquals("스팸차단 외의 *** 문자", filter.mask("스팸차단 외의 스.팸 문자"));
    }

    @Test
    void supportsStrictModeWithoutObfuscationSkipping() {
        ProfanityTrieFilter strict = ProfanityTrieFilter.builder()
                .addWord("불법도박")
                .ignoreObfuscationChars(false)
                .build();

        assertFalse(strict.containsProfanity("불.법.도.박"));
        assertTrue(strict.containsProfanity("불법도박"));
    }

    @Test
    void handlesCleanTextEmptyInputAndNullChecks() {
        ProfanityTrieFilter filter = ProfanityTrieFilter.of(List.of("욕설"));
        assertFalse(filter.containsProfanity("건전한 문장입니다."));
        assertEquals("건전한 문장입니다.", filter.mask("건전한 문장입니다."));
        assertEquals("", filter.mask(""));
        assertTrue(filter.findMatches("").isEmpty());
        assertThrows(NullPointerException.class, () -> filter.findMatches(null));
        assertThrows(NullPointerException.class, () -> filter.mask(null));
    }
}
