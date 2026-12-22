package com.msp.time.market;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Objects;
import java.util.Set;

/**
 * Stock exchange trading session classifier for KRX ({@code Asia/Seoul}) and NYSE ({@code America/New_York}),
 * distinguishing pre-market, regular continuous trading, closing auction, after-hours, and closed states.
 */
public final class MarketTradingHoursCalculator {

    public enum Market {
        KRX(ZoneId.of("Asia/Seoul")),
        NYSE(ZoneId.of("America/New_York"));

        private final ZoneId zone;

        Market(ZoneId zone) {
            this.zone = zone;
        }

        public ZoneId zone() {
            return zone;
        }
    }

    public enum Session { PRE_MARKET, REGULAR, CLOSING_AUCTION, AFTER_HOURS, CLOSED }

    private MarketTradingHoursCalculator() {}

    public static Session classify(Market market, Instant instant, Set<LocalDate> holidays) {
        Objects.requireNonNull(market, "market cannot be null");
        Objects.requireNonNull(instant, "instant cannot be null");
        Set<LocalDate> hols = holidays == null ? Set.of() : holidays;
        ZonedDateTime zdt = instant.atZone(market.zone());
        DayOfWeek dow = zdt.getDayOfWeek();
        if (dow == DayOfWeek.SATURDAY || dow == DayOfWeek.SUNDAY || hols.contains(zdt.toLocalDate())) {
            return Session.CLOSED;
        }
        LocalTime t = zdt.toLocalTime();
        if (market == Market.KRX) {
            if (!t.isBefore(LocalTime.of(8, 30)) && t.isBefore(LocalTime.of(9, 0))) return Session.PRE_MARKET;
            if (!t.isBefore(LocalTime.of(9, 0)) && t.isBefore(LocalTime.of(15, 20))) return Session.REGULAR;
            if (!t.isBefore(LocalTime.of(15, 20)) && t.isBefore(LocalTime.of(15, 30))) return Session.CLOSING_AUCTION;
            if (!t.isBefore(LocalTime.of(15, 40)) && t.isBefore(LocalTime.of(18, 0))) return Session.AFTER_HOURS;
            return Session.CLOSED;
        } else {
            if (!t.isBefore(LocalTime.of(4, 0)) && t.isBefore(LocalTime.of(9, 30))) return Session.PRE_MARKET;
            if (!t.isBefore(LocalTime.of(9, 30)) && t.isBefore(LocalTime.of(16, 0))) return Session.REGULAR;
            if (!t.isBefore(LocalTime.of(16, 0)) && t.isBefore(LocalTime.of(20, 0))) return Session.AFTER_HOURS;
            return Session.CLOSED;
        }
    }

    public static boolean isRegularOpen(Market market, Instant instant, Set<LocalDate> holidays) {
        return classify(market, instant, holidays) == Session.REGULAR;
    }

    public static ZonedDateTime nextRegularOpen(Market market, Instant afterInstant, Set<LocalDate> holidays) {
        Objects.requireNonNull(market, "market cannot be null");
        Objects.requireNonNull(afterInstant, "afterInstant cannot be null");
        Set<LocalDate> hols = holidays == null ? Set.of() : holidays;
        LocalTime openTime = market == Market.KRX ? LocalTime.of(9, 0) : LocalTime.of(9, 30);
        ZonedDateTime zdt = afterInstant.atZone(market.zone());
        LocalDate d = zdt.toLocalDate();
        if (!zdt.toLocalTime().isBefore(openTime)) {
            d = d.plusDays(1);
        }
        while (d.getDayOfWeek() == DayOfWeek.SATURDAY || d.getDayOfWeek() == DayOfWeek.SUNDAY || hols.contains(d)) {
            d = d.plusDays(1);
        }
        return ZonedDateTime.of(d, openTime, market.zone());
    }
}
