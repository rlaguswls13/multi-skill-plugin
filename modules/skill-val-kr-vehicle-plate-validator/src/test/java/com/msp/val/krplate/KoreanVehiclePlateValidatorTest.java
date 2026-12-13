package com.msp.val.krplate;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class KoreanVehiclePlateValidatorTest {

    @Test
    void validatesNew8CharPrivateAndEmergencyPlates() {
        VehiclePlateResult passenger = KoreanVehiclePlateValidator.validate(" 123 가 4568 ");
        assertTrue(passenger.valid());
        assertEquals("123가4568", passenger.normalizedPlate());
        assertEquals(PlateFormat.NEW_8_CHAR, passenger.format());
        assertEquals(VehicleCategory.PASSENGER, passenger.vehicleCategory());
        assertEquals(UsageType.PRIVATE, passenger.usageType());
        assertTrue(passenger.evEligible());

        VehiclePlateResult emergency = KoreanVehiclePlateValidator.validate("998나1190");
        assertTrue(emergency.valid());
        assertEquals(VehicleCategory.EMERGENCY, emergency.vehicleCategory());
        assertEquals(998, emergency.typeCode());
    }

    @Test
    void validatesOld7CharAndRentalPlates() {
        VehiclePlateResult oldPrivate = KoreanVehiclePlateValidator.validate("12노3456");
        assertTrue(oldPrivate.valid());
        assertEquals(PlateFormat.OLD_7_CHAR, oldPrivate.format());
        assertEquals(VehicleCategory.PASSENGER, oldPrivate.vehicleCategory());
        assertEquals(UsageType.PRIVATE, oldPrivate.usageType());
        assertTrue(oldPrivate.evEligible());

        VehiclePlateResult rental = KoreanVehiclePlateValidator.validate("145허7890");
        assertTrue(rental.valid());
        assertEquals(UsageType.RENTAL, rental.usageType());
        assertTrue(rental.evEligible());

        assertTrue(KoreanVehiclePlateValidator.validate("22하1111").usageType() == UsageType.RENTAL);
        assertTrue(KoreanVehiclePlateValidator.validate("333호2222").usageType() == UsageType.RENTAL);
    }

    @Test
    void validatesRegionalCommercialAndParcelTruckPlates() {
        VehiclePlateResult taxi = KoreanVehiclePlateValidator.validate("서울34바5678");
        assertTrue(taxi.valid());
        assertEquals(PlateFormat.REGIONAL_OLD, taxi.format());
        assertEquals("서울", taxi.region());
        assertEquals(UsageType.COMMERCIAL, taxi.usageType());
        assertEquals(VehicleCategory.PASSENGER, taxi.vehicleCategory());
        assertFalse(taxi.evEligible());

        VehiclePlateResult parcelTruck = KoreanVehiclePlateValidator.validate("경기82배1234");
        assertTrue(parcelTruck.valid());
        assertEquals(VehicleCategory.TRUCK, parcelTruck.vehicleCategory());
        assertEquals(UsageType.COMMERCIAL, parcelTruck.usageType());

        // '배' is disallowed on passenger cars
        VehiclePlateResult invalidParcel = KoreanVehiclePlateValidator.validate("12배3456");
        assertFalse(invalidParcel.valid());
    }

    @Test
    void validatesAndNormalizesDiplomaticPlates() {
        VehiclePlateResult dip = KoreanVehiclePlateValidator.validate("외교 012 345");
        assertTrue(dip.valid());
        assertEquals("외교012-345", dip.normalizedPlate());
        assertEquals(PlateFormat.DIPLOMATIC, dip.format());
        assertEquals(VehicleCategory.DIPLOMATIC, dip.vehicleCategory());
        assertEquals(UsageType.DIPLOMATIC, dip.usageType());
        assertFalse(dip.evEligible());
    }

    @Test
    void rejectsDisallowedHangulInvalidRegionsAndMalformedInputs() {
        assertFalse(KoreanVehiclePlateValidator.isValid("123카4567")); // disallowed Hangul '카'
        assertFalse(KoreanVehiclePlateValidator.isValid("12타3456"));  // disallowed Hangul '타'
        assertFalse(KoreanVehiclePlateValidator.isValid("00가1234"));  // type code 00 invalid
        assertFalse(KoreanVehiclePlateValidator.isValid("평양12가3456")); // unknown region
        assertFalse(KoreanVehiclePlateValidator.isValid("서울123가4567")); // regional cannot be 3 digits
        assertFalse(KoreanVehiclePlateValidator.isValid("123가456"));  // serial only 3 digits
        assertFalse(KoreanVehiclePlateValidator.isValid("  "));
        assertFalse(KoreanVehiclePlateValidator.isValid(null));
    }

    @Test
    void normalizeStripsSpacesAndCanonicalizesDiplomaticHyphen() {
        assertEquals("123가4567", KoreanVehiclePlateValidator.normalize(" 123 가 4567 "));
        assertEquals("영사100-200", KoreanVehiclePlateValidator.normalize("영사100200"));
        assertEquals("", KoreanVehiclePlateValidator.normalize(null));
    }
}
