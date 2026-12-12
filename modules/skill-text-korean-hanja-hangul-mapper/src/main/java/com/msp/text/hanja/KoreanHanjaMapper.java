package com.msp.text.hanja;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Korean Hanja -&gt; Hangul reading converter with algorithmic Dueum-beopchik (두음법칙)
 * initial-sound rule support and extensible character/word custom dictionaries.
 */
public final class KoreanHanjaMapper {

    private static final int HANGUL_BASE = 0xAC00;
    private static final int HANGUL_END = 0xD7A3;

    private static final Map<Character, String> DEFAULT_CHAR_MAP = buildDefaultCharMap();
    private static final Map<String, String> DEFAULT_WORD_OVERRIDES = buildDefaultWordOverrides();
    private static final KoreanHanjaMapper DEFAULT_INSTANCE = builder().build();

    private final Map<Character, String> charMap;
    private final Map<String, String> wordOverrides;
    private final int maxOverrideLength;
    private final boolean applyDueum;

    private KoreanHanjaMapper(Builder builder) {
        this.charMap = Collections.unmodifiableMap(new HashMap<>(builder.charMap));
        this.wordOverrides = Collections.unmodifiableMap(new HashMap<>(builder.wordOverrides));
        int maxLen = 0;
        for (String key : this.wordOverrides.keySet()) {
            if (key.length() > maxLen) {
                maxLen = key.length();
            }
        }
        this.maxOverrideLength = maxLen;
        this.applyDueum = builder.applyDueum;
    }

    public static KoreanHanjaMapper defaults() {
        return DEFAULT_INSTANCE;
    }

    public static Builder builder() {
        return new Builder();
    }

    /**
     * Converts Hanja characters in {@code text} to Korean Hangul using the default dictionary
     * and Dueum-beopchik initial-sound rules.
     */
    public static String convert(String text) {
        return DEFAULT_INSTANCE.toHangul(text);
    }

    /**
     * Returns {@code true} if {@code text} contains at least one CJK Unified Ideograph (Hanja).
     */
    public static boolean containsHanja(String text) {
        Objects.requireNonNull(text, "text must not be null");
        for (int i = 0; i < text.length(); i++) {
            if (isHanja(text.charAt(i))) {
                return true;
            }
        }
        return false;
    }

    /**
     * Returns {@code true} if the given character is in a CJK Unified Ideographs / Compatibility Ideographs block.
     */
    public static boolean isHanja(char ch) {
        return (ch >= '\u4E00' && ch <= '\u9FFF')
                || (ch >= '\u3400' && ch <= '\u4DBF')
                || (ch >= '\uF900' && ch <= '\uFAFF');
    }

    /**
     * Applies Korean Dueum-beopchik (두음법칙) to a single Hangul syllable when it occurs at a word-initial position.
     */
    public static char applyDueumRule(char syllable) {
        if (syllable < HANGUL_BASE || syllable > HANGUL_END) {
            return syllable;
        }
        int idx = syllable - HANGUL_BASE;
        int cho = idx / (21 * 28);
        int jung = (idx % (21 * 28)) / 28;
        int jong = idx % 28;

        boolean isYOrI = jung == 2 || jung == 6 || jung == 7 || jung == 12 || jung == 17 || jung == 20;
        if (cho == 2 && isYOrI) {
            // ㄴ + (ㅑ,ㅕ,ㅖ,ㅛ,ㅠ,ㅣ) -> ㅇ
            cho = 11;
        } else if (cho == 5) {
            if (isYOrI) {
                // ㄹ + (ㅑ,ㅕ,ㅖ,ㅛ,ㅠ,ㅣ) -> ㅇ
                cho = 11;
            } else if (jung == 0 || jung == 1 || jung == 4 || jung == 5
                    || jung == 8 || jung == 11 || jung == 13 || jung == 18) {
                // ㄹ + (ㅏ,ㅐ,ㅓ,ㅔ,ㅗ,ㅚ,ㅜ,ㅡ) -> ㄴ
                cho = 2;
            }
        }
        return (char) (HANGUL_BASE + (cho * 21 + jung) * 28 + jong);
    }

    /**
     * Converts Hanja characters in {@code text} into Hangul readings, preserving non-Hanja and unknown characters.
     */
    public String toHangul(String text) {
        Objects.requireNonNull(text, "text must not be null");
        if (text.isEmpty()) {
            return "";
        }

        StringBuilder out = new StringBuilder(text.length());
        int n = text.length();
        int i = 0;
        while (i < n) {
            // 1. Check longest-match multi-character word overrides first
            if (maxOverrideLength > 0) {
                int maxTry = Math.min(maxOverrideLength, n - i);
                String matchedOverride = null;
                int matchedLen = 0;
                for (int len = maxTry; len >= 2; len--) {
                    String candidate = text.substring(i, i + len);
                    String override = wordOverrides.get(candidate);
                    if (override != null) {
                        matchedOverride = override;
                        matchedLen = len;
                        break;
                    }
                }
                if (matchedOverride != null) {
                    out.append(matchedOverride);
                    i += matchedLen;
                    continue;
                }
            }

            // 2. Single character Hanja lookup + optional Dueum-beopchik
            char ch = text.charAt(i);
            String reading = charMap.get(ch);
            if (reading != null) {
                boolean wordInitial = (i == 0) || !isWordContinuation(text.charAt(i - 1));
                if (applyDueum && wordInitial && reading.length() == 1) {
                    out.append(applyDueumRule(reading.charAt(0)));
                } else {
                    out.append(reading);
                }
            } else {
                out.append(ch);
            }
            i++;
        }
        return out.toString();
    }

    private static boolean isWordContinuation(char prev) {
        return isHanja(prev) || (prev >= HANGUL_BASE && prev <= HANGUL_END) || Character.isDigit(prev);
    }

    private static Map<String, String> buildDefaultWordOverrides() {
        Map<String, String> m = new HashMap<>();
        m.put("六月", "유월");
        m.put("十月", "시월");
        m.put("不實", "부실");
        m.put("困難", "곤란");
        m.put("承諾", "승낙");
        m.put("木瓜", "모과");
        m.put("許諾", "허락");
        return Collections.unmodifiableMap(m);
    }

    private static Map<Character, String> buildDefaultCharMap() {
        Map<Character, String> m = new HashMap<>();
        // Countries, regions, cities
        put(m, '大', "대"); put(m, '韓', "한"); put(m, '民', "민"); put(m, '國', "국");
        put(m, '美', "미"); put(m, '日', "일"); put(m, '本', "본"); put(m, '中', "중");
        put(m, '英', "영"); put(m, '獨', "독"); put(m, '佛', "불"); put(m, '北', "북");
        put(m, '南', "남"); put(m, '東', "동"); put(m, '西', "서"); put(m, '京', "경");
        put(m, '釜', "부"); put(m, '山', "산"); put(m, '仁', "인"); put(m, '川', "천");
        put(m, '特', "특"); put(m, '別', "별"); put(m, '市', "시"); put(m, '道', "도");
        put(m, '郡', "군"); put(m, '區', "구"); put(m, '洞', "동"); put(m, '島', "도");
        put(m, '江', "강"); put(m, '海', "해"); put(m, '天', "천"); put(m, '地', "지");

        // Numbers & Time
        put(m, '一', "일"); put(m, '二', "이"); put(m, '三', "삼"); put(m, '四', "사");
        put(m, '五', "오"); put(m, '六', "륙"); put(m, '七', "칠"); put(m, '八', "팔");
        put(m, '九', "구"); put(m, '十', "십"); put(m, '百', "백"); put(m, '千', "천");
        put(m, '萬', "만"); put(m, '億', "억"); put(m, '兆', "조"); put(m, '零', "령");
        put(m, '年', "년"); put(m, '月', "월"); put(m, '時', "시"); put(m, '分', "분");
        put(m, '秒', "초"); put(m, '週', "주"); put(m, '春', "춘"); put(m, '夏', "하");
        put(m, '秋', "추"); put(m, '冬', "동"); put(m, '今', "금"); put(m, '昨', "작");
        put(m, '明', "명"); put(m, '前', "전"); put(m, '後', "후"); put(m, '間', "간");

        // Dueum-beopchik high-frequency characters (stored in original ㄴ/ㄹ reading)
        put(m, '女', "녀"); put(m, '念', "념"); put(m, '寧', "녕"); put(m, '尿', "뇨");
        put(m, '歷', "력"); put(m, '力', "력"); put(m, '連', "련"); put(m, '練', "련");
        put(m, '列', "렬"); put(m, '烈', "렬"); put(m, '領', "령"); put(m, '令', "령");
        put(m, '例', "례"); put(m, '禮', "례"); put(m, '料', "료"); put(m, '療', "료");
        put(m, '龍', "룡"); put(m, '流', "류"); put(m, '柳', "류"); put(m, '留', "류");
        put(m, '陸', "륙"); put(m, '律', "률"); put(m, '率', "률"); put(m, '隆', "륭");
        put(m, '李', "리"); put(m, '理', "리"); put(m, '利', "리"); put(m, '里', "리");
        put(m, '離', "리"); put(m, '林', "림"); put(m, '臨', "림"); put(m, '立', "립");
        put(m, '羅', "라"); put(m, '樂', "락"); put(m, '落', "락"); put(m, '亂', "란");
        put(m, '卵', "란"); put(m, '覽', "람"); put(m, '浪', "랑"); put(m, '來', "래");
        put(m, '冷', "랭"); put(m, '勞', "로"); put(m, '老', "로"); put(m, '路', "로");
        put(m, '露', "로"); put(m, '錄', "록"); put(m, '論', "론"); put(m, '雷', "뢰");
        put(m, '樓', "루"); put(m, '淚', "루"); put(m, '陵', "릉");

        // Society, economy, politics, law, education, tech
        put(m, '人', "인"); put(m, '男', "남"); put(m, '子', "자"); put(m, '少', "소");
        put(m, '青', "청"); put(m, '長', "장"); put(m, '王', "왕"); put(m, '氏', "씨");
        put(m, '家', "가"); put(m, '族', "족"); put(m, '父', "부"); put(m, '母', "모");
        put(m, '兄', "형"); put(m, '弟', "제"); put(m, '友', "우"); put(m, '愛', "애");
        put(m, '心', "심"); put(m, '身', "신"); put(m, '生', "생"); put(m, '活', "활");
        put(m, '死', "사"); put(m, '名', "명"); put(m, '字', "자"); put(m, '語', "어");
        put(m, '言', "언"); put(m, '文', "문"); put(m, '化', "화"); put(m, '藝', "예");
        put(m, '術', "술"); put(m, '音', "음"); put(m, '美', "미"); put(m, '書', "서");
        put(m, '史', "사"); put(m, '記', "기"); put(m, '事', "사"); put(m, '件', "건");
        put(m, '新', "신"); put(m, '聞', "문"); put(m, '報', "보"); put(m, '告', "고");
        put(m, '社', "사"); put(m, '會', "회"); put(m, '經', "경"); put(m, '濟', "제");
        put(m, '政', "정"); put(m, '治', "치"); put(m, '府', "부"); put(m, '統', "통");
        put(m, '法', "법"); put(m, '院', "원"); put(m, '判', "판"); put(m, '決', "결");
        put(m, '權', "권"); put(m, '義', "의"); put(m, '務', "무"); put(m, '責', "책");
        put(m, '任', "임"); put(m, '自', "자"); put(m, '由', "유"); put(m, '平', "평");
        put(m, '和', "화"); put(m, '主', "주"); put(m, '世', "세"); put(m, '界', "계");
        put(m, '全', "전"); put(m, '球', "구"); put(m, '未', "미"); put(m, '現', "현");
        put(m, '在', "재"); put(m, '過', "과"); put(m, '去', "거"); put(m, '代', "대");
        put(m, '學', "학"); put(m, '校', "교"); put(m, '敎', "교"); put(m, '育', "육");
        put(m, '師', "사"); put(m, '科', "과"); put(m, '技', "기"); put(m, '工', "공");
        put(m, '業', "업"); put(m, '産', "산"); put(m, '企', "기"); put(m, '商', "상");
        put(m, '金', "금"); put(m, '融', "융"); put(m, '銀', "은"); put(m, '行', "행");
        put(m, '資', "자"); put(m, '株', "주"); put(m, '式', "식"); put(m, '場', "장");
        put(m, '價', "가"); put(m, '格', "격"); put(m, '稅', "세"); put(m, '費', "비");
        put(m, '動', "동"); put(m, '勤', "근"); put(m, '職', "직"); put(m, '員', "원");
        put(m, '發', "발"); put(m, '展', "전"); put(m, '開', "개"); put(m, '始', "시");
        put(m, '終', "종"); put(m, '完', "완"); put(m, '成', "성"); put(m, '功', "공");
        put(m, '失', "실"); put(m, '敗', "패"); put(m, '問', "문"); put(m, '題', "제");
        put(m, '解', "해"); put(m, '答', "답"); put(m, '案', "안"); put(m, '計', "계");
        put(m, '劃', "획"); put(m, '目', "목"); put(m, '標', "표"); put(m, '結', "결");
        put(m, '果', "과"); put(m, '原', "원"); put(m, '因', "인"); put(m, '然', "연");
        put(m, '環', "환"); put(m, '境', "경"); put(m, '氣', "기"); put(m, '候', "후");
        put(m, '水', "수"); put(m, '火', "화"); put(m, '木', "목"); put(m, '土', "토");
        put(m, '電', "전"); put(m, '子', "자"); put(m, '情', "정"); put(m, '通', "통");
        put(m, '信', "신"); put(m, '網', "망"); put(m, '安', "안"); put(m, '保', "보");
        put(m, '恐', "공"); put(m, '內', "내"); put(m, '外', "외"); put(m, '上', "상");
        put(m, '中', "중"); put(m, '下', "하"); put(m, '高', "고"); put(m, '低', "저");
        put(m, '多', "다"); put(m, '小', "소"); put(m, '正', "정"); put(m, '反', "반");
        put(m, '不', "불"); put(m, '無', "무"); put(m, '有', "유"); put(m, '可', "가");
        put(m, '能', "능"); put(m, '必', "필"); put(m, '要', "요"); put(m, '重', "중");
        put(m, '實', "실"); put(m, '體', "체"); put(m, '用', "용"); put(m, '品', "품");
        put(m, '物', "물"); put(m, '質', "질"); put(m, '量', "량"); put(m, '數', "수");
        put(m, '度', "도"); put(m, '率', "률"); put(m, '表', "표"); put(m, '圖', "도");
        put(m, '檢', "검"); put(m, '索', "색"); put(m, '引', "인"); put(m, '出', "출");
        put(m, '入', "입"); put(m, '變', "변"); put(m, '換', "환"); put(m, '規', "규");
        put(m, '則', "칙"); put(m, '準', "준"); put(m, '設', "설"); put(m, '定', "정");
        return Collections.unmodifiableMap(m);
    }

    private static void put(Map<Character, String> map, char hanja, String hangul) {
        map.put(hanja, hangul);
    }

    public static final class Builder {
        private final Map<Character, String> charMap = new HashMap<>(DEFAULT_CHAR_MAP);
        private final Map<String, String> wordOverrides = new HashMap<>(DEFAULT_WORD_OVERRIDES);
        private boolean applyDueum = true;

        private Builder() {
        }

        public Builder applyDueum(boolean enabled) {
            this.applyDueum = enabled;
            return this;
        }

        public Builder putChar(char hanja, String hangul) {
            Objects.requireNonNull(hangul, "hangul must not be null");
            this.charMap.put(hanja, hangul);
            return this;
        }

        public Builder putChars(Map<Character, String> mappings) {
            Objects.requireNonNull(mappings, "mappings must not be null");
            this.charMap.putAll(mappings);
            return this;
        }

        public Builder putWordOverride(String hanjaWord, String hangulWord) {
            Objects.requireNonNull(hanjaWord, "hanjaWord must not be null");
            Objects.requireNonNull(hangulWord, "hangulWord must not be null");
            if (hanjaWord.length() < 2) {
                throw new IllegalArgumentException("Word override must be at least 2 characters: " + hanjaWord);
            }
            this.wordOverrides.put(hanjaWord, hangulWord);
            return this;
        }

        public Builder putWordOverrides(Map<String, String> overrides) {
            Objects.requireNonNull(overrides, "overrides must not be null");
            overrides.forEach(this::putWordOverride);
            return this;
        }

        public KoreanHanjaMapper build() {
            return new KoreanHanjaMapper(this);
        }
    }
}
