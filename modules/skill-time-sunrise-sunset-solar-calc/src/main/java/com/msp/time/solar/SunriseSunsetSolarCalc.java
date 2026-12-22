package com.msp.time.solar;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.Objects;

/**
 * NOAA-based astronomical solar calculator computing UTC sunrise, solar noon, sunset,
 * and day length from WGS-84 latitude/longitude and calendar date.
 */
public final class SunriseSunsetSolarCalc {

    public record SolarTimes(ZonedDateTime sunriseUtc, ZonedDateTime solarNoonUtc, ZonedDateTime sunsetUtc, Duration dayLength) {}

    private SunriseSunsetSolarCalc() {}

    public static SolarTimes calculate(double latitude, double longitude, LocalDate date) {
        if (latitude < -66.0 || latitude > 66.0 || longitude < -180.0 || longitude > 180.0) {
            throw new IllegalArgumentException("Latitude must be in [-66, 66] and longitude in [-180, 180]");
        }
        Objects.requireNonNull(date, "date cannot be null");

        int n = date.getDayOfYear();
        double gamma = 2.0 * Math.PI / 365.0 * (n - 1);
        double eqTime = 229.18 * (0.000075
                + 0.001868 * Math.cos(gamma) - 0.032077 * Math.sin(gamma)
                - 0.014615 * Math.cos(2 * gamma) - 0.040849 * Math.sin(2 * gamma));
        double decl = 0.006918 - 0.399912 * Math.cos(gamma) + 0.070257 * Math.sin(gamma)
                - 0.006758 * Math.cos(2 * gamma) + 0.000907 * Math.sin(2 * gamma)
                - 0.002697 * Math.cos(3 * gamma) + 0.00148 * Math.sin(3 * gamma);

        double latRad = Math.toRadians(latitude);
        double zenithRad = Math.toRadians(90.833);
        double cosHa = (Math.cos(zenithRad) / (Math.cos(latRad) * Math.cos(decl))) - Math.tan(latRad) * Math.tan(decl);
        cosHa = Math.max(-1.0, Math.min(1.0, cosHa));
        double haDeg = Math.toDegrees(Math.acos(cosHa));

        double solarNoonMin = 720.0 - 4.0 * longitude - eqTime;
        double sunriseMin = solarNoonMin - 4.0 * haDeg;
        double sunsetMin = solarNoonMin + 4.0 * haDeg;

        ZonedDateTime midnight = ZonedDateTime.of(date, LocalTime.MIDNIGHT, ZoneOffset.UTC);
        ZonedDateTime sunrise = midnight.plusSeconds(Math.round(sunriseMin * 60.0));
        ZonedDateTime noon = midnight.plusSeconds(Math.round(solarNoonMin * 60.0));
        ZonedDateTime sunset = midnight.plusSeconds(Math.round(sunsetMin * 60.0));
        return new SolarTimes(sunrise, noon, sunset, Duration.between(sunrise, sunset));
    }
}
