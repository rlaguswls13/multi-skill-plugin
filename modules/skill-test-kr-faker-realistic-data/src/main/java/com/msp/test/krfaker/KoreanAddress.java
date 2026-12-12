package com.msp.test.krfaker;

/**
 * Structured South Korean road-name address (도로명주소).
 */
public record KoreanAddress(
        String postalCode,
        String cityProvince,
        String district,
        String roadName,
        int buildingNumber,
        String detailAddress
) {

    /**
     * Returns the road-name address without postal code (e.g. {@code 서울특별시 강남구 테헤란로 152, 302호}).
     */
    public String roadAddress() {
        return cityProvince + " " + district + " " + roadName + " " + buildingNumber + ", " + detailAddress;
    }

    /**
     * Returns the full formatted address including 5-digit postal code.
     */
    public String fullAddress() {
        return "[" + postalCode + "] " + roadAddress();
    }
}
