package com.msp.val.kraddress;

import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class KoreanPostalAddressValidatorTest {

    @Test
    void validatesBoundaryAndRepresentativePostalCodesWithRegionLookup() {
        PostalCodeResult seoulMin = KoreanPostalAddressValidator.validatePostalCode("01000");
        assertTrue(seoulMin.valid());
        assertEquals(KoreanRegion.SEOUL, seoulMin.region());

        PostalCodeResult gangnam = KoreanPostalAddressValidator.validatePostalCode(" 06236 ");
        assertTrue(gangnam.valid());
        assertEquals("06236", gangnam.normalizedCode());
        assertEquals(KoreanRegion.SEOUL, gangnam.region());

        PostalCodeResult sejong = KoreanPostalAddressValidator.validatePostalCode("30103");
        assertTrue(sejong.valid());
        assertEquals(KoreanRegion.SEJONG, sejong.region());

        PostalCodeResult jejuMax = KoreanPostalAddressValidator.validatePostalCode("63644");
        assertTrue(jejuMax.valid());
        assertEquals(KoreanRegion.JEJU, jejuMax.region());

        assertEquals(Optional.of(KoreanRegion.BUSAN), KoreanPostalAddressValidator.lookupRegionByPostalCode("48058"));
    }

    @Test
    void rejectsOutOfRangeAndMalformedPostalCodes() {
        assertFalse(KoreanPostalAddressValidator.isValidPostalCode("00999"));
        assertFalse(KoreanPostalAddressValidator.isValidPostalCode("63645"));
        assertFalse(KoreanPostalAddressValidator.isValidPostalCode("1234"));
        assertFalse(KoreanPostalAddressValidator.isValidPostalCode("0623A"));
        assertFalse(KoreanPostalAddressValidator.isValidPostalCode("   "));
        assertFalse(KoreanPostalAddressValidator.isValidPostalCode(null));
    }

    @Test
    void normalizesAbbreviationsWhitespaceAndHyphensForRoadNameAddress() {
        AddressValidationResult result = KoreanPostalAddressValidator.validateAddress(
                "  서울시   강남구   테헤란로   152 - 1  (역삼동) "
        );

        assertTrue(result.valid());
        assertEquals(AddressType.ROAD_NAME, result.addressType());
        assertEquals(KoreanRegion.SEOUL, result.region());
        assertEquals("서울특별시 강남구 테헤란로 152-1 (역삼동)", result.normalizedAddress());
    }

    @Test
    void validatesJibunAndSejongSpecialCityAddresses() {
        AddressValidationResult jibun = KoreanPostalAddressValidator.validateAddress(
                "경기 성남시 분당구 정자동 178-1"
        );
        assertTrue(jibun.valid());
        assertEquals(AddressType.JIBUN, jibun.addressType());
        assertEquals(KoreanRegion.GYEONGGI, jibun.region());
        assertEquals("경기도 성남시 분당구 정자동 178-1", jibun.normalizedAddress());

        AddressValidationResult sejong = KoreanPostalAddressValidator.validateAddress(
                "세종시 한누리대로 2130"
        );
        assertTrue(sejong.valid());
        assertEquals(AddressType.ROAD_NAME, sejong.addressType());
        assertEquals(KoreanRegion.SEJONG, sejong.region());
        assertEquals("세종특별자치시 한누리대로 2130", sejong.normalizedAddress());
    }

    @Test
    void detectsRegionMismatchBetweenPostalCodeAndAddress() {
        AddressValidationResult matched = KoreanPostalAddressValidator.validateAddressWithPostalCode(
                "06236", "서울 강남구 테헤란로 152"
        );
        assertTrue(matched.valid());

        AddressValidationResult mismatched = KoreanPostalAddressValidator.validateAddressWithPostalCode(
                "48058", "서울 강남구 테헤란로 152"
        );
        assertFalse(mismatched.valid());
        assertTrue(mismatched.errors().stream().anyMatch(e -> e.contains("does not match")));
    }

    @Test
    void rejectsIncompleteOrMalformedAddresses() {
        AddressValidationResult noBuildingNo = KoreanPostalAddressValidator.validateAddress("서울특별시 강남구 테헤란로");
        assertFalse(noBuildingNo.valid());
        assertEquals(AddressType.UNKNOWN, noBuildingNo.addressType());

        AddressValidationResult noSido = KoreanPostalAddressValidator.validateAddress("강남구 테헤란로 152");
        assertFalse(noSido.valid());
        assertNull(noSido.region());
    }
}
