package com.msp.val.kraddress;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Pure Java 21 validator and normalizer for South Korean 5-digit postal codes ({@code 01000}–{@code 63644})
 * and Korean road-name (도로명) / jibun (지번) addresses.
 */
public final class KoreanPostalAddressValidator {

    public static final int MIN_POSTAL_CODE = 1000;
    public static final int MAX_POSTAL_CODE = 63644;

    private static final Pattern FIVE_DIGITS = Pattern.compile("^\\d{5}$");
    private static final Pattern WHITESPACE_RUN = Pattern.compile("\\s+");
    private static final Pattern HYPHEN_SPACES = Pattern.compile("(\\d)\\s*-\\s*(\\d)");

    // Road-name: token ending in 대로 / 로 / 길 followed by optional 지하 and building number (e.g. 테헤란로 152, 강남대로102길 12-3)
    private static final Pattern ROAD_NAME_PATTERN = Pattern.compile(
            "(?:^|\\s)[가-힣0-9·]+(?:대로|로|길)\\s+(?:지하\\s*)?\\d+(?:-\\d+)?(?:\\s|,|\\(|$)"
    );

    // Jibun: token ending in 동 / 읍 / 면 / 리 / 가 followed by optional 산 and lot number (e.g. 정자동 178-1, 애월읍 산 12-3)
    private static final Pattern JIBUN_PATTERN = Pattern.compile(
            "(?:^|\\s)[가-힣0-9]+(?:동|읍|면|리|가)\\s+(?:산\\s*)?\\d+(?:-\\d+)?(?:번지)?(?:\\s|,|\\(|$)"
    );

    private static final Pattern SIGUNGU_TOKEN = Pattern.compile("^[가-힣]+(?:시|군|구)$");

    private static final Map<String, KoreanRegion> REGION_ALIASES = Map.ofEntries(
            Map.entry("서울", KoreanRegion.SEOUL),
            Map.entry("서울시", KoreanRegion.SEOUL),
            Map.entry("서울특별시", KoreanRegion.SEOUL),
            Map.entry("경기", KoreanRegion.GYEONGGI),
            Map.entry("경기도", KoreanRegion.GYEONGGI),
            Map.entry("인천", KoreanRegion.INCHEON),
            Map.entry("인천시", KoreanRegion.INCHEON),
            Map.entry("인천광역시", KoreanRegion.INCHEON),
            Map.entry("강원", KoreanRegion.GANGWON),
            Map.entry("강원도", KoreanRegion.GANGWON),
            Map.entry("강원특별자치도", KoreanRegion.GANGWON),
            Map.entry("충북", KoreanRegion.CHUNGBUK),
            Map.entry("충청북도", KoreanRegion.CHUNGBUK),
            Map.entry("세종", KoreanRegion.SEJONG),
            Map.entry("세종시", KoreanRegion.SEJONG),
            Map.entry("세종특별자치시", KoreanRegion.SEJONG),
            Map.entry("충남", KoreanRegion.CHUNGNAM),
            Map.entry("충청남도", KoreanRegion.CHUNGNAM),
            Map.entry("대전", KoreanRegion.DAEJEON),
            Map.entry("대전시", KoreanRegion.DAEJEON),
            Map.entry("대전광역시", KoreanRegion.DAEJEON),
            Map.entry("경북", KoreanRegion.GYEONGBUK),
            Map.entry("경상북도", KoreanRegion.GYEONGBUK),
            Map.entry("대구", KoreanRegion.DAEGU),
            Map.entry("대구시", KoreanRegion.DAEGU),
            Map.entry("대구광역시", KoreanRegion.DAEGU),
            Map.entry("울산", KoreanRegion.ULSAN),
            Map.entry("울산시", KoreanRegion.ULSAN),
            Map.entry("울산광역시", KoreanRegion.ULSAN),
            Map.entry("부산", KoreanRegion.BUSAN),
            Map.entry("부산시", KoreanRegion.BUSAN),
            Map.entry("부산광역시", KoreanRegion.BUSAN),
            Map.entry("경남", KoreanRegion.GYEONGNAM),
            Map.entry("경상남도", KoreanRegion.GYEONGNAM),
            Map.entry("전북", KoreanRegion.JEONBUK),
            Map.entry("전라북도", KoreanRegion.JEONBUK),
            Map.entry("전북특별자치도", KoreanRegion.JEONBUK),
            Map.entry("전남", KoreanRegion.JEONNAM),
            Map.entry("전라남도", KoreanRegion.JEONNAM),
            Map.entry("광주", KoreanRegion.GWANGJU),
            Map.entry("광주시", KoreanRegion.GWANGJU),
            Map.entry("광주광역시", KoreanRegion.GWANGJU),
            Map.entry("제주", KoreanRegion.JEJU),
            Map.entry("제주도", KoreanRegion.JEJU),
            Map.entry("제주특별자치도", KoreanRegion.JEJU)
    );

    private KoreanPostalAddressValidator() {
    }

    public static PostalCodeResult validatePostalCode(String postalCode) {
        if (postalCode == null || postalCode.isBlank()) {
            return PostalCodeResult.invalid("", "Postal code must not be null or blank");
        }
        String trimmed = postalCode.trim();
        if (!FIVE_DIGITS.matcher(trimmed).matches()) {
            return PostalCodeResult.invalid(trimmed, "Postal code must be exactly 5 ASCII digits");
        }
        int numeric = Integer.parseInt(trimmed);
        if (numeric < MIN_POSTAL_CODE || numeric > MAX_POSTAL_CODE) {
            return PostalCodeResult.invalid(trimmed, "Postal code must be within 01000-63644");
        }
        int prefix = numeric / 1000;
        Optional<KoreanRegion> region = KoreanRegion.fromPostalPrefix(prefix);
        if (region.isEmpty()) {
            return PostalCodeResult.invalid(trimmed, "Unrecognized Korean postal prefix: " + prefix);
        }
        return PostalCodeResult.ok(trimmed, region.get());
    }

    public static boolean isValidPostalCode(String postalCode) {
        return validatePostalCode(postalCode).valid();
    }

    public static Optional<KoreanRegion> lookupRegionByPostalCode(String postalCode) {
        PostalCodeResult result = validatePostalCode(postalCode);
        return result.valid() ? Optional.of(result.region()) : Optional.empty();
    }

    public static String normalizeAddress(String rawAddress) {
        if (rawAddress == null) {
            return "";
        }
        String collapsed = WHITESPACE_RUN.matcher(rawAddress.trim()).replaceAll(" ");
        if (collapsed.isEmpty()) {
            return "";
        }
        collapsed = HYPHEN_SPACES.matcher(collapsed).replaceAll("$1-$2");

        String[] tokens = collapsed.split(" ", 2);
        KoreanRegion region = REGION_ALIASES.get(tokens[0]);
        if (region != null) {
            return tokens.length == 2 ? region.fullName() + " " + tokens[1] : region.fullName();
        }
        return collapsed;
    }

    public static AddressValidationResult validateAddress(String rawAddress) {
        if (rawAddress == null || rawAddress.isBlank()) {
            return new AddressValidationResult(false, AddressType.UNKNOWN, null, "", List.of("Address must not be blank"));
        }

        String normalized = normalizeAddress(rawAddress);
        String[] tokens = normalized.split(" ");
        List<String> errors = new ArrayList<>();

        KoreanRegion region = REGION_ALIASES.get(tokens[0]);
        if (region == null) {
            errors.add("Missing or unrecognized leading Korean province/city (시/도)");
        } else if (region != KoreanRegion.SEJONG) {
            if (tokens.length < 2 || !SIGUNGU_TOKEN.matcher(tokens[1]).matches()) {
                errors.add("Missing valid sigungu (시/군/구) after " + region.fullName());
            }
        }

        boolean isRoad = ROAD_NAME_PATTERN.matcher(normalized).find();
        boolean isJibun = !isRoad && JIBUN_PATTERN.matcher(normalized).find();

        AddressType type;
        if (isRoad) {
            type = AddressType.ROAD_NAME;
        } else if (isJibun) {
            type = AddressType.JIBUN;
        } else {
            type = AddressType.UNKNOWN;
            errors.add("Address must contain a valid road-name (대로/로/길 + 건물번호) or jibun (동/읍/면/리/가 + 번지) segment");
        }

        return new AddressValidationResult(errors.isEmpty(), type, region, normalized, errors);
    }

    public static AddressValidationResult validateAddressWithPostalCode(String postalCode, String rawAddress) {
        PostalCodeResult postalResult = validatePostalCode(postalCode);
        AddressValidationResult addressResult = validateAddress(rawAddress);

        List<String> combinedErrors = new ArrayList<>(addressResult.errors());
        if (!postalResult.valid()) {
            combinedErrors.add("Invalid postal code: " + postalResult.errorReason());
        } else if (addressResult.region() != null && postalResult.region() != addressResult.region()) {
            combinedErrors.add("Postal code region (" + postalResult.region().fullName()
                    + ") does not match address region (" + addressResult.region().fullName() + ")");
        }

        return new AddressValidationResult(
                combinedErrors.isEmpty(),
                addressResult.addressType(),
                addressResult.region(),
                addressResult.normalizedAddress(),
                combinedErrors
        );
    }
}
