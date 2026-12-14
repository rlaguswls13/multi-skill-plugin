package com.msp.time.krage;

import java.time.LocalDate;
import java.time.Month;
import java.time.Period;
import java.time.Year;
import java.time.temporal.ChronoUnit;
import java.util.Objects;

/**
 * Korean statutory Man-Age (만 나이 통일법), Year-Age (연 나이), Traditional Age (세는 나이),
 * and next birthday D-Day calculator with leap-day (Feb 29) handling (Pure Java 21).
 */
public final class KoreanAgeCalculator {

    public record AgeBreakdown(int manAge, int yearAge, int koreanCountingAge,
                               boolean isAdultByCivilLaw, long daysUntilNextBirthday) {
    }

    private KoreanAgeCalculator() {
    }

    public static AgeBreakdown calculate(LocalDate birthDate, LocalDate referenceDate) {
        Objects.requireNonNull(birthDate, "birthDate");
        Objects.requireNonNull(referenceDate, "referenceDate");
        if (birthDate.isAfter(referenceDate)) {
            throw new IllegalArgumentException("birthDate must not be after referenceDate");
        }
        int manAge = Period.between(birthDate, referenceDate).getYears();
        int yearAge = referenceDate.getYear() - birthDate.getYear();
        int countingAge = yearAge + 1;
        boolean adult = manAge >= 19; // Korean Civil Act adult age = 19

        LocalDate nextBday = birthdayInYear(birthDate, referenceDate.getYear());
        if (nextBday.isBefore(referenceDate)) {
            nextBday = birthdayInYear(birthDate, referenceDate.getYear() + 1);
        }
        long dDay = ChronoUnit.DAYS.between(referenceDate, nextBday);
        return new AgeBreakdown(manAge, yearAge, countingAge, adult, dDay);
    }

    private static LocalDate birthdayInYear(LocalDate birthDate, int year) {
        if (birthDate.getMonth() == Month.FEBRUARY && birthDate.getDayOfMonth() == 29 && !Year.isLeap(year)) {
            return LocalDate.of(year, Month.FEBRUARY, 28);
        }
        return LocalDate.of(year, birthDate.getMonth(), birthDate.getDayOfMonth());
    }
}
