package com.msp.text.csvsniff;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CsvDialectAutoSnifferTest {

    @Test
    void sniffsSemicolonDelimitedCsvWithHeader() {
        String sample = """
                id;name;price
                1;"Item;A";1200
                2;"Item;B";2500
                """;
        var dialect = CsvDialectAutoSniffer.sniff(sample);
        assertEquals(';', dialect.delimiter());
        assertEquals('"', dialect.quoteChar());
        assertTrue(dialect.hasHeader());
        assertEquals(3, dialect.columnCount());
    }

    @Test
    void sniffsTsvWithoutHeader() {
        String sample = "10\t20\t30\n40\t50\t60\n";
        var dialect = CsvDialectAutoSniffer.sniff(sample);
        assertEquals('\t', dialect.delimiter());
        assertFalse(dialect.hasHeader());
        assertEquals(3, dialect.columnCount());
    }

    @Test
    void rejectsBlankSample() {
        assertThrows(IllegalArgumentException.class, () -> CsvDialectAutoSniffer.sniff("   \n  "));
    }
}
