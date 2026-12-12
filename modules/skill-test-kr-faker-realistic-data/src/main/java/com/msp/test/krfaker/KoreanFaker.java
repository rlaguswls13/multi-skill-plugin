package com.msp.test.krfaker;

import java.util.List;
import java.util.Objects;
import java.util.Random;

/**
 * Deterministic seeded Korean realistic test data generator producing Korean full names,
 * {@code 010-XXXX-XXXX} mobile phone numbers, 5-digit postal codes, Seoul/Busan/Gyeonggi
 * road addresses, NTS-checksum-valid business registration numbers ({@code XXX-XX-XXXXX}),
 * and realistic Korean company names.
 */
public final class KoreanFaker {

    private static final String[] FAMILY_NAMES = {
            "김", "이", "박", "최", "정", "강", "조", "윤", "장", "임",
            "한", "오", "서", "신", "권", "황", "안", "송", "류", "홍"
    };

    private static final String[] GIVEN_NAMES = {
            "민준", "서준", "도윤", "예준", "시우", "하준", "주원", "지호", "지후", "준우",
            "서연", "서윤", "지우", "서현", "하은", "하윤", "민서", "지유", "윤서", "채원",
            "수빈", "현우", "지민", "유진", "태현", "은서", "다은", "승현", "준서", "소율"
    };

    private static final String[] COMPANY_PREFIXES = {
            "한빛", "미래", "태성", "세움", "누리", "다온", "가온", "넥스트", "청솔", "보람",
            "아람", "솔빛", "에이펙스", "클라우드", "스마트", "동방", "신성", "우리", "하늘", "별빛"
    };

    private static final String[] COMPANY_SUFFIXES = {
            "테크", "솔루션즈", "시스템즈", "로지스틱스", "커머스",
            "네트웍스", "바이오", "엔지니어링", "인포텍", "모빌리티"
    };

    private record RoadTemplate(String cityProvince, String district, String roadName, int postalMin, int postalMax) {
    }

    private static final List<RoadTemplate> ROAD_TEMPLATES = List.of(
            // Seoul (서울특별시: 01000 ~ 08866)
            new RoadTemplate("서울특별시", "강남구", "테헤란로", 6000, 6399),
            new RoadTemplate("서울특별시", "서초구", "반포대로", 6500, 6799),
            new RoadTemplate("서울특별시", "마포구", "월드컵북로", 3900, 4199),
            new RoadTemplate("서울특별시", "송파구", "올림픽로", 5500, 5899),
            new RoadTemplate("서울특별시", "종로구", "세종대로", 3000, 3199),
            // Busan (부산광역시: 46000 ~ 49527)
            new RoadTemplate("부산광역시", "해운대구", "센텀중앙로", 48000, 48199),
            new RoadTemplate("부산광역시", "부산진구", "서면로", 47200, 47399),
            new RoadTemplate("부산광역시", "수영구", "광안해변로", 48200, 48399),
            // Gyeonggi (경기도: 10000 ~ 18635)
            new RoadTemplate("경기도", "성남시 분당구", "판교역로", 13400, 13699),
            new RoadTemplate("경기도", "수원시 영통구", "광교중앙로", 16500, 16699),
            new RoadTemplate("경기도", "용인시 수지구", "포은대로", 16800, 16999)
    );

    private static final int[] BRN_WEIGHTS = {1, 3, 7, 1, 3, 7, 1, 3, 5};

    private final long seed;
    private final Random random;

    public KoreanFaker(long seed) {
        this.seed = seed;
        this.random = new Random(seed);
    }

    public static KoreanFaker withSeed(long seed) {
        return new KoreanFaker(seed);
    }

    public long seed() {
        return seed;
    }

    public String familyName() {
        return FAMILY_NAMES[random.nextInt(FAMILY_NAMES.length)];
    }

    public String givenName() {
        return GIVEN_NAMES[random.nextInt(GIVEN_NAMES.length)];
    }

    /**
     * Generates a realistic Korean full name (e.g. {@code 김민준}, {@code 이서연}).
     */
    public String fullName() {
        return familyName() + givenName();
    }

    /**
     * Generates a realistic South Korean mobile number formatted as {@code 010-XXXX-XXXX}.
     */
    public String phoneNumber() {
        int middle = 1000 + random.nextInt(9000);
        int last = random.nextInt(10000);
        return String.format("010-%04d-%04d", middle, last);
    }

    /**
     * Generates a realistic 5-digit South Korean postal code ({@code 01000}..{@code 63644}).
     */
    public String postalCode() {
        RoadTemplate template = ROAD_TEMPLATES.get(random.nextInt(ROAD_TEMPLATES.size()));
        int code = template.postalMin + random.nextInt(template.postalMax - template.postalMin + 1);
        return String.format("%05d", code);
    }

    /**
     * Generates a realistic Seoul, Busan, or Gyeonggi road-name address with matched 5-digit postal code.
     */
    public KoreanAddress roadAddress() {
        RoadTemplate template = ROAD_TEMPLATES.get(random.nextInt(ROAD_TEMPLATES.size()));
        int code = template.postalMin + random.nextInt(template.postalMax - template.postalMin + 1);
        String postal = String.format("%05d", code);
        int buildingNo = 1 + random.nextInt(450);
        int floor = 1 + random.nextInt(25);
        int unit = 1 + random.nextInt(12);
        String detail = String.format("%d%02d호", floor, unit);
        return new KoreanAddress(
                postal,
                template.cityProvince,
                template.district,
                template.roadName,
                buildingNo,
                detail
        );
    }

    /**
     * Generates a realistic Korean company name (e.g. {@code (주)한빛테크}, {@code 주식회사 미래솔루션즈}).
     */
    public String companyName() {
        String prefix = COMPANY_PREFIXES[random.nextInt(COMPANY_PREFIXES.length)];
        String suffix = COMPANY_SUFFIXES[random.nextInt(COMPANY_SUFFIXES.length)];
        return random.nextBoolean()
                ? "(주)" + prefix + suffix
                : "주식회사 " + prefix + suffix;
    }

    /**
     * Generates a checksum-valid South Korean Business Registration Number (사업자등록번호)
     * formatted as {@code XXX-XX-XXXXX}.
     */
    public String businessRegistrationNumber() {
        int[] digits = new int[10];
        // Tax office code (101..899)
        int office = 101 + random.nextInt(799);
        digits[0] = office / 100;
        digits[1] = (office / 10) % 10;
        digits[2] = office % 10;
        // Entity type code (81..88 for corporations or 01..79 for individuals)
        int entity = 1 + random.nextInt(88);
        digits[3] = entity / 10;
        digits[4] = entity % 10;
        // Serial digits (0001..9999)
        int serial = 1 + random.nextInt(9999);
        digits[5] = (serial / 1000) % 10;
        digits[6] = (serial / 100) % 10;
        digits[7] = (serial / 10) % 10;
        digits[8] = serial % 10;

        digits[9] = computeBrnCheckDigit(digits);

        return String.format("%d%d%d-%d%d-%d%d%d%d%d",
                digits[0], digits[1], digits[2],
                digits[3], digits[4],
                digits[5], digits[6], digits[7], digits[8], digits[9]);
    }

    /**
     * Generates a complete realistic {@link KoreanPerson} bundle.
     */
    public KoreanPerson person() {
        String family = familyName();
        String given = givenName();
        return new KoreanPerson(
                family + given,
                family,
                given,
                phoneNumber(),
                roadAddress(),
                companyName(),
                businessRegistrationNumber()
        );
    }

    /**
     * Validates a South Korean Business Registration Number ({@code XXX-XX-XXXXX} or 10 digits)
     * against the official National Tax Service (NTS) checksum algorithm.
     */
    public static boolean isValidBusinessRegistrationNumber(String brn) {
        if (brn == null) {
            return false;
        }
        String normalized = brn.replace("-", "");
        if (normalized.length() != 10) {
            return false;
        }
        int[] digits = new int[10];
        for (int i = 0; i < 10; i++) {
            char c = normalized.charAt(i);
            if (c < '0' || c > '9') {
                return false;
            }
            digits[i] = c - '0';
        }
        return digits[9] == computeBrnCheckDigit(digits);
    }

    private static int computeBrnCheckDigit(int[] digits) {
        Objects.requireNonNull(digits);
        int sum = 0;
        for (int i = 0; i < 9; i++) {
            sum += digits[i] * BRN_WEIGHTS[i];
        }
        sum += (digits[8] * 5) / 10;
        return (10 - (sum % 10)) % 10;
    }
}
