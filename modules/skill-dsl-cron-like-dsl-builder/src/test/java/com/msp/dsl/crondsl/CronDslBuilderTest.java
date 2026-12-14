package com.msp.dsl.crondsl;

import org.junit.jupiter.api.Test;

import java.time.DayOfWeek;

import static org.junit.jupiter.api.Assertions.*;

class CronDslBuilderTest {

    @Test
    void buildsStandardFiveFieldCronExpressions() {
        assertEquals("*/5 * * * *", CronDslBuilder.everyMinutes(5));
        assertEquals("15 * * * *", CronDslBuilder.hourlyAt(15));
        assertEquals("30 9 * * *", CronDslBuilder.dailyAt(9, 30));
        assertEquals("0 18 * * 1-5", CronDslBuilder.weekdaysAt(18, 0));
        assertEquals("0 8 * * 1", CronDslBuilder.weeklyOn(DayOfWeek.MONDAY, 8, 0));
        assertEquals("0 0 * * 0", CronDslBuilder.weeklyOn(DayOfWeek.SUNDAY, 0, 0));
        assertEquals("0 2 1 * *", CronDslBuilder.monthlyOnDay(1, 2, 0));
    }

    @Test
    void supportsFluentCustomOverrides() {
        String expr = CronDslBuilder.schedule().minute("0").hour("6").month("1,7").build();
        assertEquals("0 6 * 1,7 *", expr);
    }

    @Test
    void rejectsOutOfRangeTimeFields() {
        assertThrows(IllegalArgumentException.class, () -> CronDslBuilder.everyMinutes(0));
        assertThrows(IllegalArgumentException.class, () -> CronDslBuilder.dailyAt(24, 0));
        assertThrows(IllegalArgumentException.class, () -> CronDslBuilder.monthlyOnDay(32, 0, 0));
    }
}
