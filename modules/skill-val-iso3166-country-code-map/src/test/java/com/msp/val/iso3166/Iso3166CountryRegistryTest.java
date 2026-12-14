package com.msp.val.iso3166;

import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class Iso3166CountryRegistryTest {

    @Test
    void convertsBetweenAlpha2AndAlpha3() {
        assertEquals(Optional.of("KOR"), Iso3166CountryRegistry.toAlpha3("kr"));
        assertEquals(Optional.of("KR"), Iso3166CountryRegistry.toAlpha2("KOR"));
        assertEquals(Optional.of("USA"), Iso3166CountryRegistry.toAlpha3("US"));
        assertEquals(Optional.of("JPN"), Iso3166CountryRegistry.toAlpha3("JP"));
    }

    @Test
    void rejectsUnknownCountryCodes() {
        assertFalse(Iso3166CountryRegistry.isValid("XX"));
        assertFalse(Iso3166CountryRegistry.isValid("ZZZ"));
        assertFalse(Iso3166CountryRegistry.isValid(""));
    }

    @Test
    void providesEnglishCountryDisplayName() {
        var info = Iso3166CountryRegistry.lookup("KR").orElseThrow();
        assertFalse(info.englishName().isBlank());
    }
}
