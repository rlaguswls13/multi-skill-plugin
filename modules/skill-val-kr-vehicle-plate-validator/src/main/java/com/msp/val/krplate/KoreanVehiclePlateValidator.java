package com.msp.val.krplate;

import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pure Java 21 validator and classifier for South Korean vehicle license plates:
 * 8-char new plates ({@code 123가4568}), 7-char old plates ({@code 12가3456}),
 * regional prefix plates ({@code 서울34바5678}), diplomatic plates ({@code 외교123-456}),
 * commercial/rental Hangul usage classification, and EV blue-plate eligibility.
 */
public final class KoreanVehiclePlateValidator {

    private static final Set<String> VALID_REGIONS = Set.of(
            "서울", "부산", "대구", "인천", "광주", "대전", "울산", "세종",
            "경기", "강원", "충북", "충남", "전북", "전남", "경북", "경남", "제주"
    );

    private static final Set<String> PRIVATE_USAGE_CHARS = Set.of(
            "가", "나", "다", "라", "마",
            "거", "너", "더", "러", "머", "버", "서", "어", "저",
            "고", "노", "도", "로", "모", "보", "소", "오", "조",
            "구", "누", "두", "루", "무", "부", "수", "우", "주"
    );

    private static final Set<String> COMMERCIAL_USAGE_CHARS = Set.of("아", "바", "사", "자", "배");
    private static final Set<String> RENTAL_USAGE_CHARS = Set.of("허", "하", "호");

    private static final Pattern STANDARD_PLATE = Pattern.compile(
            "^([가-힣]{2})?(\\d{2,3})([가-힣])(\\d{4})$"
    );

    private static final Pattern DIPLOMATIC_PLATE = Pattern.compile(
            "^(외교|영사|준외|준영|국기|협정|대표)(\\d{3})-?(\\d{3})$"
    );

    private static final Pattern WHITESPACE = Pattern.compile("\\s+");

    private KoreanVehiclePlateValidator() {
    }

    public static String normalize(String rawPlate) {
        if (rawPlate == null) {
            return "";
        }
        String compact = WHITESPACE.matcher(rawPlate.trim()).replaceAll("");
        Matcher dip = DIPLOMATIC_PLATE.matcher(compact);
        if (dip.matches()) {
            return dip.group(1) + dip.group(2) + "-" + dip.group(3);
        }
        return compact;
    }

    public static boolean isValid(String rawPlate) {
        return validate(rawPlate).valid();
    }

    public static VehiclePlateResult validate(String rawPlate) {
        if (rawPlate == null || rawPlate.isBlank()) {
            return VehiclePlateResult.invalid("", "License plate must not be null or blank");
        }
        String compact = WHITESPACE.matcher(rawPlate.trim()).replaceAll("");

        // 1. Diplomatic plates (e.g. 외교123-456, 영사001234)
        Matcher dipMatcher = DIPLOMATIC_PLATE.matcher(compact);
        if (dipMatcher.matches()) {
            String prefix = dipMatcher.group(1);
            String countryCode = dipMatcher.group(2);
            String seq = dipMatcher.group(3);
            String normalized = prefix + countryCode + "-" + seq;
            return new VehiclePlateResult(
                    true,
                    normalized,
                    PlateFormat.DIPLOMATIC,
                    null,
                    Integer.parseInt(countryCode),
                    prefix,
                    seq,
                    VehicleCategory.DIPLOMATIC,
                    UsageType.DIPLOMATIC,
                    false,
                    null
            );
        }

        // 2. Standard 7-char / 8-char / regional plates
        Matcher stdMatcher = STANDARD_PLATE.matcher(compact);
        if (!stdMatcher.matches()) {
            return VehiclePlateResult.invalid(compact, "Plate does not match Korean license plate format");
        }

        String region = stdMatcher.group(1);
        String typeCodeStr = stdMatcher.group(2);
        String usageChar = stdMatcher.group(3);
        String serial = stdMatcher.group(4);

        if (region != null && !VALID_REGIONS.contains(region)) {
            return VehiclePlateResult.invalid(compact, "Unrecognized Korean region prefix: " + region);
        }
        if (region != null && typeCodeStr.length() != 2) {
            return VehiclePlateResult.invalid(compact, "Regional prefix plates must have a 2-digit type code");
        }

        int typeCode = Integer.parseInt(typeCodeStr);
        if (typeCodeStr.length() == 2 && (typeCode < 1 || typeCode > 99)) {
            return VehiclePlateResult.invalid(compact, "2-digit type code must be between 01 and 99");
        }
        if (typeCodeStr.length() == 3 && (typeCode < 100 || typeCode > 999)) {
            return VehiclePlateResult.invalid(compact, "3-digit type code must be between 100 and 999");
        }

        UsageType usageType = classifyUsage(usageChar);
        if (usageType == UsageType.UNKNOWN) {
            return VehiclePlateResult.invalid(compact, "Disallowed Hangul usage character: " + usageChar);
        }

        // Parcel delivery '배' is strictly for commercial trucks (80-97 or 800-979)
        VehicleCategory category = classifyCategory(typeCode, typeCodeStr.length() == 3);
        if ("배".equals(usageChar) && category != VehicleCategory.TRUCK) {
            return VehiclePlateResult.invalid(compact, "Usage character '배' is only permitted for truck type codes");
        }

        PlateFormat format;
        if (region != null) {
            format = PlateFormat.REGIONAL_OLD;
        } else if (typeCodeStr.length() == 3) {
            format = PlateFormat.NEW_8_CHAR;
        } else {
            format = PlateFormat.OLD_7_CHAR;
        }

        // In Korea, blue EV plates are issued to non-commercial (private & rental) standard plates
        boolean evEligible = (format == PlateFormat.NEW_8_CHAR || format == PlateFormat.OLD_7_CHAR)
                && (usageType == UsageType.PRIVATE || usageType == UsageType.RENTAL);

        return new VehiclePlateResult(
                true,
                compact,
                format,
                region,
                typeCode,
                usageChar,
                serial,
                category,
                usageType,
                evEligible,
                null
        );
    }

    private static UsageType classifyUsage(String usageChar) {
        if (PRIVATE_USAGE_CHARS.contains(usageChar)) {
            return UsageType.PRIVATE;
        }
        if (COMMERCIAL_USAGE_CHARS.contains(usageChar)) {
            return UsageType.COMMERCIAL;
        }
        if (RENTAL_USAGE_CHARS.contains(usageChar)) {
            return UsageType.RENTAL;
        }
        return UsageType.UNKNOWN;
    }

    private static VehicleCategory classifyCategory(int code, boolean threeDigit) {
        if (threeDigit) {
            if (code >= 100 && code <= 699) {
                return VehicleCategory.PASSENGER;
            }
            if (code >= 700 && code <= 799) {
                return VehicleCategory.VAN_BUS;
            }
            if (code >= 800 && code <= 979) {
                return VehicleCategory.TRUCK;
            }
            if (code >= 980 && code <= 997) {
                return VehicleCategory.SPECIAL;
            }
            if (code >= 998 && code <= 999) {
                return VehicleCategory.EMERGENCY;
            }
            return VehicleCategory.UNKNOWN;
        }
        if (code >= 1 && code <= 69) {
            return VehicleCategory.PASSENGER;
        }
        if (code >= 70 && code <= 79) {
            return VehicleCategory.VAN_BUS;
        }
        if (code >= 80 && code <= 97) {
            return VehicleCategory.TRUCK;
        }
        if (code >= 98 && code <= 99) {
            return VehicleCategory.SPECIAL;
        }
        return VehicleCategory.UNKNOWN;
    }
}
