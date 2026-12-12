package com.msp.text.hanja;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class KoreanHanjaMapperTest {

    @Test
    void convertsCommonKoreanHanjaWordsAndMixedSentences() {
        assertEquals("대한민국", KoreanHanjaMapper.convert("大韓民國"));
        assertEquals("서울특별시 경제사회", KoreanHanjaMapper.convert("서울特別市 經濟社會"));
        assertEquals("인공지능 과학기술 2026년", KoreanHanjaMapper.convert("인공지능 科學技術 2026年"));
    }

    @Test
    void appliesDueumBeopchikAtWordInitialPositionsOnly() {
        // Word-initial Dueum-beopchik: 녀->여, 력->역, 로->노, 래->내, 리->이, 룡->용, 라->나
        assertEquals("여자", KoreanHanjaMapper.convert("女子"));
        assertEquals("남녀", KoreanHanjaMapper.convert("男女"));
        assertEquals("역사", KoreanHanjaMapper.convert("歷史"));
        assertEquals("경력", KoreanHanjaMapper.convert("經歷"));
        assertEquals("노동", KoreanHanjaMapper.convert("勞動"));
        assertEquals("근로", KoreanHanjaMapper.convert("勤勞"));
        assertEquals("내일", KoreanHanjaMapper.convert("來日"));
        assertEquals("미래", KoreanHanjaMapper.convert("未來"));
        assertEquals("이씨", KoreanHanjaMapper.convert("李氏"));
        assertEquals("용산 공룡", KoreanHanjaMapper.convert("龍山 恐龍"));
        assertEquals("신라", KoreanHanjaMapper.convert("新羅"));
    }

    @Test
    void supportsDisablingDueumBeopchik() {
        KoreanHanjaMapper northStyle = KoreanHanjaMapper.builder()
                .applyDueum(false)
                .build();
        assertEquals("녀자 력사 로동", northStyle.toHangul("女子 歷史 勞動"));
    }

    @Test
    void appliesIrregularWordOverridesAndCustomDictionaryExtensions() {
        assertEquals("유월 시월 곤란", KoreanHanjaMapper.convert("六月 十月 困難"));

        KoreanHanjaMapper custom = KoreanHanjaMapper.builder()
                .putChar('韓', "한")
                .putChar('醫', "의")
                .putWordOverride("不實", "부실")
                .putWordOverride("韓國語", "한국어")
                .build();
        assertEquals("한의 한국어 부실", custom.toHangul("韓醫 韓國語 不實"));
    }

    @Test
    void detectsHanjaAndPreservesUnknownCharacters() {
        assertTrue(KoreanHanjaMapper.containsHanja("서울 特別市"));
        assertFalse(KoreanHanjaMapper.containsHanja("서울특별시 2026"));
        assertEquals("", KoreanHanjaMapper.convert(""));
        assertEquals("한글 ABC 123", KoreanHanjaMapper.convert("한글 ABC 123"));
    }

    @Test
    void rejectsNullAndInvalidOverrideInputs() {
        assertThrows(NullPointerException.class, () -> KoreanHanjaMapper.convert(null));
        assertThrows(NullPointerException.class, () -> KoreanHanjaMapper.containsHanja(null));
        assertThrows(IllegalArgumentException.class, () ->
                KoreanHanjaMapper.builder().putWordOverride("韓", "한"));
    }
}
