package com.msp.time.ganji;

/**
 * Korean 60-year Sexagenary cycle (갑자/간지, 천간, 지지, 12간지 띠, 오행 색상) calculator (Pure Java 21).
 */
public final class SexagenaryGanjiCalculator {

    private static final String[] STEMS_KR = {"갑", "을", "병", "정", "무", "기", "경", "신", "임", "계"};
    private static final String[] STEMS_HANJA = {"甲", "乙", "丙", "丁", "戊", "己", "庚", "辛", "壬", "癸"};
    private static final String[] BRANCHES_KR = {"자", "축", "인", "묘", "진", "사", "오", "미", "신", "유", "술", "해"};
    private static final String[] BRANCHES_HANJA = {"子", "丑", "寅", "卯", "辰", "巳", "午", "未", "申", "酉", "戌", "亥"};
    private static final String[] ZODIAC_KR = {"쥐", "소", "호랑이", "토끼", "용", "뱀", "말", "양", "원숭이", "닭", "개", "돼지"};
    private static final String[] ELEMENT_COLOR_KR = {"청(목)", "청(목)", "적(화)", "적(화)", "황(토)", "황(토)", "백(금)", "백(금)", "흑(수)", "흑(수)"};

    public record GanjiYear(int year, String koreanName, String hanjaName,
                            String zodiacAnimal, String elementColor, int cycleIndex) {
    }

    private SexagenaryGanjiCalculator() {
    }

    /**
     * Computes the 60-year Ganji metadata for a Gregorian year (1984 = 갑자년, cycleIndex = 0).
     */
    public static GanjiYear ofYear(int year) {
        int stemIdx = Math.floorMod(year - 4, 10);
        int branchIdx = Math.floorMod(year - 4, 12);
        int cycleIdx = Math.floorMod(year - 4, 60);
        return new GanjiYear(
                year,
                STEMS_KR[stemIdx] + BRANCHES_KR[branchIdx],
                STEMS_HANJA[stemIdx] + BRANCHES_HANJA[branchIdx],
                ZODIAC_KR[branchIdx],
                ELEMENT_COLOR_KR[stemIdx],
                cycleIdx
        );
    }

    public static int nextYearWithCycleIndex(int fromYear, int targetCycleIndex) {
        if (targetCycleIndex < 0 || targetCycleIndex >= 60) {
            throw new IllegalArgumentException("targetCycleIndex must be 0..59");
        }
        int cur = Math.floorMod(fromYear - 4, 60);
        int delta = Math.floorMod(targetCycleIndex - cur, 60);
        return fromYear + (delta == 0 ? 60 : delta);
    }
}
