package com.msp.test.krfaker;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class KoreanFakerTest {

    @Test
    void sameSeedProducesIdenticalKoreanPersonas() {
        KoreanFaker f1 = KoreanFaker.withSeed(2026L);
        KoreanFaker f2 = KoreanFaker.withSeed(2026L);

        for (int i = 0; i < 10; i++) {
            assertEquals(f1.person(), f2.person());
        }
    }

    @Test
    void generatedNamesPhonesAndPostalCodesMatchKoreanFormats() {
        KoreanFaker faker = KoreanFaker.withSeed(77L);

        for (int i = 0; i < 30; i++) {
            String name = faker.fullName();
            assertEquals(3, name.length(), "standard Korean full name should be 3 Hangul syllables: " + name);
            assertTrue(name.matches("[가-힣]{3}"), "name must be Hangul: " + name);

            String phone = faker.phoneNumber();
            assertTrue(phone.matches("010-\\d{4}-\\d{4}"), "invalid phone format: " + phone);

            String postal = faker.postalCode();
            assertTrue(postal.matches("\\d{5}"), "postal code must be 5 digits: " + postal);
        }
    }

    @Test
    void generatedRoadAddressesCoverSeoulBusanAndGyeonggi() {
        KoreanFaker faker = KoreanFaker.withSeed(12345L);
        Set<String> cities = new HashSet<>();

        for (int i = 0; i < 50; i++) {
            KoreanAddress addr = faker.roadAddress();
            cities.add(addr.cityProvince());
            assertTrue(addr.postalCode().matches("\\d{5}"));
            assertTrue(addr.buildingNumber() >= 1);
            assertTrue(addr.fullAddress().startsWith("[" + addr.postalCode() + "] "));
        }

        assertTrue(cities.contains("서울특별시"));
        assertTrue(cities.contains("부산광역시"));
        assertTrue(cities.contains("경기도"));
    }

    @Test
    void businessRegistrationNumbersAlwaysPassOfficialNtsChecksum() {
        KoreanFaker faker = KoreanFaker.withSeed(999L);

        for (int i = 0; i < 100; i++) {
            String brn = faker.businessRegistrationNumber();
            assertTrue(brn.matches("\\d{3}-\\d{2}-\\d{5}"), "invalid BRN format: " + brn);
            assertTrue(KoreanFaker.isValidBusinessRegistrationNumber(brn), "BRN checksum failed: " + brn);
        }

        // Known valid and tampered check
        assertTrue(KoreanFaker.isValidBusinessRegistrationNumber("220-81-62517"));
        assertFalse(KoreanFaker.isValidBusinessRegistrationNumber("220-81-62518"));
        assertFalse(KoreanFaker.isValidBusinessRegistrationNumber("123-45"));
        assertFalse(KoreanFaker.isValidBusinessRegistrationNumber(null));
    }

    @Test
    void companyNamesHaveRealisticKoreanLegalFormPrefixes() {
        KoreanFaker faker = KoreanFaker.withSeed(555L);
        boolean sawParen = false;
        boolean sawFull = false;

        for (int i = 0; i < 30; i++) {
            String company = faker.companyName();
            if (company.startsWith("(주)")) {
                sawParen = true;
            } else if (company.startsWith("주식회사 ")) {
                sawFull = true;
            } else {
                fail("Unexpected company name format: " + company);
            }
        }
        assertTrue(sawParen && sawFull);
    }
}
