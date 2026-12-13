package com.msp.val.krid;

import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pure Java 21 validator and configurable PII masker for South Korean passport numbers
 * (traditional {@code M12345678} and next-gen {@code M123A4567}) and Korean driver's license numbers
 * ({@code RR-YY-XXXXXX-CC} or {@code 시도명-YY-XXXXXX-CC}).
 */
public final class KoreanPassportDriverLicenseValidator {

    private static final Pattern PASSPORT_TRADITIONAL = Pattern.compile("^([MSRGD])(\\d{8})$");
    private static final Pattern PASSPORT_NEXT_GEN = Pattern.compile("^([MSRGD])(\\d{3}[A-Z]\\d{4})$");

    private static final Pattern DRIVER_LICENSE_HYPHENATED = Pattern.compile(
            "^([0-9]{2}|[가-힣]{2,4})-(\\d{2})-(\\d{6})-(\\d{2})$"
    );
    private static final Pattern DRIVER_LICENSE_COMPACT = Pattern.compile(
            "^([0-9]{2}|[가-힣]{2,4})(\\d{2})(\\d{6})(\\d{2})$"
    );

    private static final Map<String, String> CODE_TO_REGION_NAME = Map.ofEntries(
            Map.entry("11", "서울"),
            Map.entry("12", "부산"),
            Map.entry("13", "경기"),
            Map.entry("14", "강원"),
            Map.entry("15", "충북"),
            Map.entry("16", "충남"),
            Map.entry("17", "전북"),
            Map.entry("18", "전남"),
            Map.entry("19", "경북"),
            Map.entry("20", "경남"),
            Map.entry("21", "제주"),
            Map.entry("22", "대구"),
            Map.entry("23", "인천"),
            Map.entry("24", "광주"),
            Map.entry("25", "대전"),
            Map.entry("26", "울산"),
            Map.entry("28", "경기북부")
    );

    private static final Map<String, String> REGION_NAME_TO_CODE = Map.ofEntries(
            Map.entry("서울", "11"),
            Map.entry("부산", "12"),
            Map.entry("경기", "13"),
            Map.entry("경기남부", "13"),
            Map.entry("강원", "14"),
            Map.entry("충북", "15"),
            Map.entry("충남", "16"),
            Map.entry("전북", "17"),
            Map.entry("전남", "18"),
            Map.entry("경북", "19"),
            Map.entry("경남", "20"),
            Map.entry("제주", "21"),
            Map.entry("대구", "22"),
            Map.entry("인천", "23"),
            Map.entry("광주", "24"),
            Map.entry("대전", "25"),
            Map.entry("울산", "26"),
            Map.entry("경기북부", "28")
    );

    private KoreanPassportDriverLicenseValidator() {
    }

    // --- Passport Validation & Masking ---

    public static PassportValidationResult validatePassport(String rawPassport) {
        if (rawPassport == null || rawPassport.isBlank()) {
            return PassportValidationResult.invalid("", "Passport number must not be null or blank");
        }
        String normalized = rawPassport.trim().replaceAll("[\\s-]+", "").toUpperCase(Locale.ROOT);

        Matcher trad = PASSPORT_TRADITIONAL.matcher(normalized);
        if (trad.matches()) {
            return PassportValidationResult.ok(normalized, classifyPassportType(trad.group(1).charAt(0)), false);
        }

        Matcher nextGen = PASSPORT_NEXT_GEN.matcher(normalized);
        if (nextGen.matches()) {
            return PassportValidationResult.ok(normalized, classifyPassportType(nextGen.group(1).charAt(0)), true);
        }

        return PassportValidationResult.invalid(
                normalized,
                "Passport must match Korean format: [M/S/R/G/D] + 8 digits or next-gen [M/S/R/G/D] + 3 digits + 1 letter + 4 digits"
        );
    }

    public static boolean isValidPassport(String rawPassport) {
        return validatePassport(rawPassport).valid();
    }

    public static String maskPassport(String rawPassport) {
        return maskPassport(rawPassport, KoreanIdMaskingStyle.STANDARD);
    }

    public static String maskPassport(String rawPassport, KoreanIdMaskingStyle style) {
        Objects.requireNonNull(style, "style must not be null");
        PassportValidationResult res = validatePassport(rawPassport);
        if (!res.valid()) {
            throw new IllegalArgumentException("Cannot mask invalid passport number: " + res.errorReason());
        }
        String p = res.normalized(); // always 9 chars
        return switch (style) {
            case STANDARD -> p.substring(0, 3) + "******";
            case STRICT -> p.substring(0, 1) + "********";
            case KEEP_ENDS -> p.substring(0, 2) + "*****" + p.substring(7);
        };
    }

    private static PassportType classifyPassportType(char prefix) {
        return switch (prefix) {
            case 'M' -> PassportType.ORDINARY;
            case 'S', 'G' -> PassportType.OFFICIAL;
            case 'R' -> PassportType.RESIDENCE;
            case 'D' -> PassportType.DIPLOMATIC;
            default -> PassportType.UNKNOWN;
        };
    }

    // --- Driver's License Validation & Masking ---

    public static DriverLicenseValidationResult validateDriverLicense(String rawLicense) {
        if (rawLicense == null || rawLicense.isBlank()) {
            return DriverLicenseValidationResult.invalid("", "Driver license number must not be null or blank");
        }
        String trimmed = rawLicense.trim().replaceAll("\\s+", "");

        Matcher matcher = DRIVER_LICENSE_HYPHENATED.matcher(trimmed);
        if (!matcher.matches()) {
            matcher = DRIVER_LICENSE_COMPACT.matcher(trimmed);
        }
        if (!matcher.matches()) {
            return DriverLicenseValidationResult.invalid(
                    trimmed,
                    "Driver license must match RR-YY-XXXXXX-CC (numeric region code or Korean region name)"
            );
        }

        String rawRegion = matcher.group(1);
        String yearStr = matcher.group(2);
        String serial = matcher.group(3);
        String checkDigits = matcher.group(4);

        String regionCode;
        String regionName;
        if (CODE_TO_REGION_NAME.containsKey(rawRegion)) {
            regionCode = rawRegion;
            regionName = CODE_TO_REGION_NAME.get(rawRegion);
        } else if (REGION_NAME_TO_CODE.containsKey(rawRegion)) {
            regionCode = REGION_NAME_TO_CODE.get(rawRegion);
            regionName = CODE_TO_REGION_NAME.get(regionCode);
        } else {
            return DriverLicenseValidationResult.invalid(trimmed, "Unrecognized Korean driver license region: " + rawRegion);
        }

        String normalized = regionCode + "-" + yearStr + "-" + serial + "-" + checkDigits;
        return new DriverLicenseValidationResult(
                true,
                normalized,
                regionCode,
                regionName,
                Integer.parseInt(yearStr),
                serial,
                checkDigits,
                null
        );
    }

    public static boolean isValidDriverLicense(String rawLicense) {
        return validateDriverLicense(rawLicense).valid();
    }

    public static String maskDriverLicense(String rawLicense) {
        return maskDriverLicense(rawLicense, KoreanIdMaskingStyle.STANDARD);
    }

    public static String maskDriverLicense(String rawLicense, KoreanIdMaskingStyle style) {
        Objects.requireNonNull(style, "style must not be null");
        DriverLicenseValidationResult res = validateDriverLicense(rawLicense);
        if (!res.valid()) {
            throw new IllegalArgumentException("Cannot mask invalid driver license: " + res.errorReason());
        }
        String year = String.format("%02d", res.issueYearTwoDigit());
        return switch (style) {
            case STANDARD -> res.regionCode() + "-" + year + "-******-**";
            case STRICT -> "**-**-******-**";
            case KEEP_ENDS -> res.regionCode() + "-**-****" + res.serialNumber().substring(4) + "-**";
        };
    }
}
