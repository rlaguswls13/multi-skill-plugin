package com.msp.val.kraddress;

import java.util.Optional;

/**
 * Official 17 South Korean metropolitan cities and provinces with their Korea Post 2-digit postal prefix ranges.
 */
public enum KoreanRegion {
    SEOUL("서울특별시", "서울", 1, 9),
    GYEONGGI("경기도", "경기", 10, 20),
    INCHEON("인천광역시", "인천", 21, 23),
    GANGWON("강원특별자치도", "강원", 24, 26),
    CHUNGBUK("충청북도", "충북", 27, 29),
    SEJONG("세종특별자치시", "세종", 30, 30),
    CHUNGNAM("충청남도", "충남", 31, 33),
    DAEJEON("대전광역시", "대전", 34, 35),
    GYEONGBUK("경상북도", "경북", 36, 40),
    DAEGU("대구광역시", "대구", 41, 43),
    ULSAN("울산광역시", "울산", 44, 45),
    BUSAN("부산광역시", "부산", 46, 49),
    GYEONGNAM("경상남도", "경남", 50, 53),
    JEONBUK("전북특별자치도", "전북", 54, 56),
    JEONNAM("전라남도", "전남", 57, 60),
    GWANGJU("광주광역시", "광주", 61, 62),
    JEJU("제주특별자치도", "제주", 63, 63);

    private final String fullName;
    private final String shortName;
    private final int minPrefix;
    private final int maxPrefix;

    KoreanRegion(String fullName, String shortName, int minPrefix, int maxPrefix) {
        this.fullName = fullName;
        this.shortName = shortName;
        this.minPrefix = minPrefix;
        this.maxPrefix = maxPrefix;
    }

    public String fullName() {
        return fullName;
    }

    public String shortName() {
        return shortName;
    }

    public int minPrefix() {
        return minPrefix;
    }

    public int maxPrefix() {
        return maxPrefix;
    }

    public static Optional<KoreanRegion> fromPostalPrefix(int twoDigitPrefix) {
        for (KoreanRegion region : values()) {
            if (twoDigitPrefix >= region.minPrefix && twoDigitPrefix <= region.maxPrefix) {
                return Optional.of(region);
            }
        }
        return Optional.empty();
    }
}
