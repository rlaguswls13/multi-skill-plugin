package com.msp.fin.invoice;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Generates gap-free, period-resetting invoice numbers (e.g. {@code INV-202612-00001-7})
 * with configurable prefix, zero-padded sequence width, and Mod-10 Luhn check digit.
 */
public final class InvoiceNumberSequencer {

    private static final DateTimeFormatter YM_FMT = DateTimeFormatter.ofPattern("yyyyMM");

    private final String prefix;
    private final int sequenceWidth;
    private final Map<String, Long> periodCounters = new HashMap<>();

    public InvoiceNumberSequencer(String prefix, int sequenceWidth) {
        Objects.requireNonNull(prefix, "prefix");
        if (prefix.isBlank()) throw new IllegalArgumentException("prefix must not be blank");
        if (sequenceWidth < 1 || sequenceWidth > 12) {
            throw new IllegalArgumentException("sequenceWidth must be 1..12");
        }
        this.prefix = prefix.trim().toUpperCase();
        this.sequenceWidth = sequenceWidth;
    }

    public synchronized String next(LocalDate issueDate) {
        Objects.requireNonNull(issueDate, "issueDate");
        String period = issueDate.format(YM_FMT);
        long seq = periodCounters.merge(period, 1L, Long::sum);
        String padded = String.format("%0" + sequenceWidth + "d", seq);
        int checkDigit = computeCheckDigit(period + padded);
        return prefix + "-" + period + "-" + padded + "-" + checkDigit;
    }

    public static boolean verifyCheckDigit(String invoiceNumber) {
        if (invoiceNumber == null) return false;
        String[] parts = invoiceNumber.split("-");
        if (parts.length != 4 || parts[3].length() != 1) return false;
        String digits = parts[1] + parts[2];
        if (!digits.matches("\\d+") || !parts[3].matches("\\d")) return false;
        return computeCheckDigit(digits) == (parts[3].charAt(0) - '0');
    }

    private static int computeCheckDigit(String digits) {
        int sum = 0;
        boolean dbl = true;
        for (int i = digits.length() - 1; i >= 0; i--) {
            int d = digits.charAt(i) - '0';
            if (dbl) {
                d *= 2;
                if (d > 9) d -= 9;
            }
            sum += d;
            dbl = !dbl;
        }
        return (10 - (sum % 10)) % 10;
    }
}
