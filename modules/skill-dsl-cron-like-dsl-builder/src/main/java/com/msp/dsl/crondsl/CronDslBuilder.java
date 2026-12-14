package com.msp.dsl.crondsl;

import java.time.DayOfWeek;
import java.util.Objects;

/**
 * Fluent human-readable scheduling DSL compiling to standard 5-field POSIX cron expressions (Pure Java 21).
 */
public final class CronDslBuilder {

    private String minute = "*";
    private String hour = "*";
    private String dayOfMonth = "*";
    private String month = "*";
    private String dayOfWeek = "*";

    private CronDslBuilder() {
    }

    public static CronDslBuilder schedule() {
        return new CronDslBuilder();
    }

    public static String everyMinutes(int step) {
        if (step < 1 || step > 59) throw new IllegalArgumentException("step must be 1..59");
        return schedule().minute("*/" + step).build();
    }

    public static String hourlyAt(int minute) {
        validateMinute(minute);
        return schedule().minute(String.valueOf(minute)).build();
    }

    public static String dailyAt(int hour, int minute) {
        validateHour(hour);
        validateMinute(minute);
        return schedule().minute(String.valueOf(minute)).hour(String.valueOf(hour)).build();
    }

    public static String weekdaysAt(int hour, int minute) {
        validateHour(hour);
        validateMinute(minute);
        return schedule().minute(String.valueOf(minute)).hour(String.valueOf(hour)).dayOfWeek("1-5").build();
    }

    public static String weeklyOn(DayOfWeek day, int hour, int minute) {
        Objects.requireNonNull(day, "day");
        validateHour(hour);
        validateMinute(minute);
        int cronDow = day == DayOfWeek.SUNDAY ? 0 : day.getValue();
        return schedule().minute(String.valueOf(minute)).hour(String.valueOf(hour))
                .dayOfWeek(String.valueOf(cronDow)).build();
    }

    public static String monthlyOnDay(int dayOfMonth, int hour, int minute) {
        if (dayOfMonth < 1 || dayOfMonth > 31) throw new IllegalArgumentException("dayOfMonth must be 1..31");
        validateHour(hour);
        validateMinute(minute);
        return schedule().minute(String.valueOf(minute)).hour(String.valueOf(hour))
                .dayOfMonth(String.valueOf(dayOfMonth)).build();
    }

    public CronDslBuilder minute(String expr) { this.minute = Objects.requireNonNull(expr); return this; }
    public CronDslBuilder hour(String expr) { this.hour = Objects.requireNonNull(expr); return this; }
    public CronDslBuilder dayOfMonth(String expr) { this.dayOfMonth = Objects.requireNonNull(expr); return this; }
    public CronDslBuilder month(String expr) { this.month = Objects.requireNonNull(expr); return this; }
    public CronDslBuilder dayOfWeek(String expr) { this.dayOfWeek = Objects.requireNonNull(expr); return this; }

    public String build() {
        return minute + " " + hour + " " + dayOfMonth + " " + month + " " + dayOfWeek;
    }

    private static void validateMinute(int m) {
        if (m < 0 || m > 59) throw new IllegalArgumentException("minute must be 0..59");
    }

    private static void validateHour(int h) {
        if (h < 0 || h > 23) throw new IllegalArgumentException("hour must be 0..23");
    }
}
