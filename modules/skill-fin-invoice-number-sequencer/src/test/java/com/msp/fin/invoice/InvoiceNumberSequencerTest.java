package com.msp.fin.invoice;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class InvoiceNumberSequencerTest {

    @Test
    void incrementsWithinMonthAndResetsNextMonth() {
        var seq = new InvoiceNumberSequencer("INV", 5);
        String i1 = seq.next(LocalDate.of(2026, 12, 1));
        String i2 = seq.next(LocalDate.of(2026, 12, 15));
        String i3 = seq.next(LocalDate.of(2027, 1, 2));

        assertTrue(i1.startsWith("INV-202612-00001-"));
        assertTrue(i2.startsWith("INV-202612-00002-"));
        assertTrue(i3.startsWith("INV-202701-00001-"));
        assertTrue(InvoiceNumberSequencer.verifyCheckDigit(i1));
        assertTrue(InvoiceNumberSequencer.verifyCheckDigit(i2));
    }

    @Test
    void detectsTamperedCheckDigit() {
        var seq = new InvoiceNumberSequencer("TAX", 4);
        String valid = seq.next(LocalDate.of(2026, 12, 15));
        int badDigit = ((valid.charAt(valid.length() - 1) - '0') + 1) % 10;
        String tampered = valid.substring(0, valid.length() - 1) + badDigit;
        assertFalse(InvoiceNumberSequencer.verifyCheckDigit(tampered));
    }

    @Test
    void rejectsInvalidConfig() {
        assertThrows(IllegalArgumentException.class, () -> new InvoiceNumberSequencer("", 4));
        assertThrows(IllegalArgumentException.class, () -> new InvoiceNumberSequencer("INV", 0));
    }
}
