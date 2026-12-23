package com.msp.net.geoutm;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class UtmWgs84ConverterTest {

    @Test
    void roundTripsSeoulInZone52N() {
        var utm = UtmWgs84Converter.toUtm(37.5665, 126.9780);
        assertEquals(52, utm.zone());
        assertEquals('N', utm.hemisphere());
        var back = UtmWgs84Converter.toWgs84(utm);
        assertEquals(37.5665, back.latitude(), 1e-5);
        assertEquals(126.9780, back.longitude(), 1e-5);
    }

    @Test
    void roundTripsSouthernHemisphereSydney() {
        var utm = UtmWgs84Converter.toUtm(-33.8688, 151.2093);
        assertEquals(56, utm.zone());
        assertEquals('S', utm.hemisphere());
        var back = UtmWgs84Converter.toWgs84(utm);
        assertEquals(-33.8688, back.latitude(), 1e-5);
        assertEquals(151.2093, back.longitude(), 1e-5);
    }

    @Test
    void rejectsPolarLatitudes() {
        assertThrows(IllegalArgumentException.class, () -> UtmWgs84Converter.toUtm(89.0, 0.0));
    }
}
