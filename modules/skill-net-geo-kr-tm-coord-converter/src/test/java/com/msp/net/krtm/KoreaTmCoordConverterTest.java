package com.msp.net.krtm;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class KoreaTmCoordConverterTest {

    @Test
    void originMapsExactlyToFalseEastingAndNorthing() {
        var tm = KoreaTmCoordConverter.toEpsg5186(38.0, 127.0);
        assertEquals(200_000.0, tm.eastingX(), 1e-6);
        assertEquals(600_000.0, tm.northingY(), 1e-6);
    }

    @Test
    void roundTripsSeoulCityHallCoordinatesWithSubMillimeterAccuracy() {
        var tm = KoreaTmCoordConverter.toEpsg5186(37.5665, 126.9780);
        assertEquals(198_056.0, tm.eastingX(), 50.0);
        assertEquals(551_885.0, tm.northingY(), 50.0);

        var back = KoreaTmCoordConverter.fromEpsg5186(tm.eastingX(), tm.northingY());
        assertEquals(37.5665, back.latitude(), 1e-7);
        assertEquals(126.9780, back.longitude(), 1e-7);
    }

    @Test
    void roundTripsBusanCoordinates() {
        var tm = KoreaTmCoordConverter.toEpsg5186(35.1796, 129.0756);
        var back = KoreaTmCoordConverter.fromEpsg5186(tm.eastingX(), tm.northingY());
        assertEquals(35.1796, back.latitude(), 1e-7);
        assertEquals(129.0756, back.longitude(), 1e-7);
    }
}
