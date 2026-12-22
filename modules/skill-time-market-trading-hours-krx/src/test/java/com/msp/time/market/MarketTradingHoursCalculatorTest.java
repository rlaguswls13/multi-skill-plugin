package com.msp.time.market;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class MarketTradingHoursCalculatorTest {

    @Test
    void classifiesKrxPreRegularClosingAndHolidaySessions() {
        var zone = MarketTradingHoursCalculator.Market.KRX.zone();
        assertEquals(MarketTradingHoursCalculator.Session.PRE_MARKET,
                MarketTradingHoursCalculator.classify(MarketTradingHoursCalculator.Market.KRX,
                        ZonedDateTime.of(2026, 6, 15, 8, 45, 0, 0, zone).toInstant(), Set.of()));
        assertEquals(MarketTradingHoursCalculator.Session.REGULAR,
                MarketTradingHoursCalculator.classify(MarketTradingHoursCalculator.Market.KRX,
                        ZonedDateTime.of(2026, 6, 15, 10, 0, 0, 0, zone).toInstant(), Set.of()));
        assertEquals(MarketTradingHoursCalculator.Session.CLOSING_AUCTION,
                MarketTradingHoursCalculator.classify(MarketTradingHoursCalculator.Market.KRX,
                        ZonedDateTime.of(2026, 6, 15, 15, 25, 0, 0, zone).toInstant(), Set.of()));
        assertEquals(MarketTradingHoursCalculator.Session.CLOSED,
                MarketTradingHoursCalculator.classify(MarketTradingHoursCalculator.Market.KRX,
                        ZonedDateTime.of(2026, 6, 15, 10, 0, 0, 0, zone).toInstant(), Set.of(LocalDate.of(2026, 6, 15))));
    }

    @Test
    void classifiesNyseRegularAndAfterHours() {
        var zone = MarketTradingHoursCalculator.Market.NYSE.zone();
        assertTrue(MarketTradingHoursCalculator.isRegularOpen(MarketTradingHoursCalculator.Market.NYSE,
                ZonedDateTime.of(2026, 6, 15, 11, 0, 0, 0, zone).toInstant(), Set.of()));
        assertEquals(MarketTradingHoursCalculator.Session.AFTER_HOURS,
                MarketTradingHoursCalculator.classify(MarketTradingHoursCalculator.Market.NYSE,
                        ZonedDateTime.of(2026, 6, 15, 17, 0, 0, 0, zone).toInstant(), Set.of()));
    }

    @Test
    void computesNextRegularOpenSkippingWeekendAndHoliday() {
        var zone = MarketTradingHoursCalculator.Market.KRX.zone();
        // Friday 2026-06-12 after open, Monday 2026-06-15 is holiday -> Tuesday 2026-06-16 09:00
        var next = MarketTradingHoursCalculator.nextRegularOpen(
                MarketTradingHoursCalculator.Market.KRX,
                ZonedDateTime.of(2026, 6, 12, 16, 0, 0, 0, zone).toInstant(),
                Set.of(LocalDate.of(2026, 6, 15)));
        assertEquals(LocalDate.of(2026, 6, 16), next.toLocalDate());
        assertEquals(9, next.getHour());
    }
}
