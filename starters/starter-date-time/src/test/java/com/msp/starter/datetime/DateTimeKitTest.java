package com.msp.starter.datetime;

import com.msp.bizday.BusinessDayCalculator;
import com.msp.dday.DDayResult;
import com.msp.solarlunar.LunarDate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.*;

class DateTimeKitTest {

    @Test
    @DisplayName("Integrated date time kit facade test")
    void testDateTimeKit() {
        // Holiday
        assertTrue(DateTimeKit.isKoreanHoliday(LocalDate.of(2024, 1, 1)));

        // Business Day
        BusinessDayCalculator biz = DateTimeKit.createKoreanBusinessDayCalculator();
        assertTrue(biz.isBusinessDay(LocalDate.of(2024, 5, 3))); // 금요일

        // Time ago
        String ago = DateTimeKit.formatTimeAgo(Instant.now().minusSeconds(10), Locale.KOREAN);
        assertNotNull(ago);

        // Iso Parse
        assertTrue(DateTimeKit.parseIsoTime("2026-10-30T12:00:00Z").isPresent());

        // Cron describe
        assertEquals("매 시 정각", DateTimeKit.describeCron("0 * * * *"));

        // D-Day
        LocalDate base = LocalDate.of(2026, 10, 30);
        DDayResult dday = DateTimeKit.calculateDDay(base.plusDays(3), base);
        assertEquals("D-3", dday.label());

        // Lunar
        LunarDate lunar = DateTimeKit.toLunarDate(LocalDate.of(2024, 2, 10)); // 설날
        assertEquals(1, lunar.month());
        assertEquals(1, lunar.day());
    }

    @Test
    @DisplayName("Convert timezones while preserving exact instant across UTC and KST")
    void testTimezoneConversion() {
        ZonedDateTime utc = ZonedDateTime.of(2026, 6, 15, 0, 0, 0, 0, ZoneId.of("UTC"));
        ZonedDateTime kst = DateTimeKit.convertTimezone(utc, "KST");

        assertEquals(utc.toInstant(), kst.toInstant());
        assertEquals(9, kst.getHour());
        assertEquals(15, kst.getDayOfMonth());

        ZonedDateTime roundTrip = DateTimeKit.convertTimezone(kst, "UTC");
        assertEquals(utc.toInstant(), roundTrip.toInstant());
        assertEquals(0, roundTrip.getHour());
    }

    @Test
    @DisplayName("Distinguish Korean public holidays, weekends, and regular business days")
    void testKoreanHolidayAndBusinessDayBoundaries() {
        assertTrue(DateTimeKit.isKoreanHoliday(LocalDate.of(2024, 3, 1)));  // 삼일절
        assertTrue(DateTimeKit.isKoreanHoliday(LocalDate.of(2024, 8, 15))); // 광복절
        assertFalse(DateTimeKit.isKoreanHoliday(LocalDate.of(2024, 5, 2))); // 평일

        BusinessDayCalculator biz = DateTimeKit.createKoreanBusinessDayCalculator();
        assertFalse(biz.isBusinessDay(LocalDate.of(2024, 1, 1)));  // 신정
        assertFalse(biz.isBusinessDay(LocalDate.of(2024, 5, 4)));  // 토요일
        assertFalse(biz.isBusinessDay(LocalDate.of(2024, 5, 5)));  // 일요일 / 어린이날
        assertTrue(biz.isBusinessDay(LocalDate.of(2024, 5, 2)));   // 목요일
    }

    @Test
    @DisplayName("Parse valid ISO-8601 strings and return empty for invalid inputs")
    void testIsoTimeParserValidAndInvalid() {
        var utc = DateTimeKit.parseIsoTime("2026-01-15T09:30:00Z");
        var offset = DateTimeKit.parseIsoTime("2026-01-15T18:30:00+09:00");
        assertTrue(utc.isPresent());
        assertTrue(offset.isPresent());
        assertEquals(utc.get(), offset.get());

        assertTrue(DateTimeKit.parseIsoTime(null).isEmpty());
        assertTrue(DateTimeKit.parseIsoTime("").isEmpty());
        assertTrue(DateTimeKit.parseIsoTime("not-a-timestamp").isEmpty());
    }

    @Test
    @DisplayName("Calculate D-Day labels for future, same-day, and past target dates")
    void testDDayFutureTodayAndPast() {
        LocalDate base = LocalDate.of(2026, 7, 1);

        DDayResult future = DateTimeKit.calculateDDay(base.plusDays(10), base);
        assertEquals("D-10", future.label());

        DDayResult today = DateTimeKit.calculateDDay(base, base);
        assertEquals("D-Day", today.label());

        DDayResult past = DateTimeKit.calculateDDay(base.minusDays(5), base);
        assertEquals("D+5", past.label());
    }

    @Test
    @DisplayName("Format relative time in English and Korean locales and convert Chuseok solar date to lunar")
    void testTimeAgoLocalesAndLunarChuseok() {
        Instant fiveMinutesAgo = Instant.now().minusSeconds(300);
        String ko = DateTimeKit.formatTimeAgo(fiveMinutesAgo, Locale.KOREAN);
        String en = DateTimeKit.formatTimeAgo(fiveMinutesAgo, Locale.ENGLISH);

        assertFalse(ko.isBlank());
        assertFalse(en.isBlank());
        assertNotEquals(ko, en);

        // 2024-09-17 is Chuseok (Lunar 8/15)
        LunarDate chuseok = DateTimeKit.toLunarDate(LocalDate.of(2024, 9, 17));
        assertEquals(8, chuseok.month());
        assertEquals(15, chuseok.day());
    }
}
