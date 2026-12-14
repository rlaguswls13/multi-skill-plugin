package com.msp.sql.csvcopy;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CsvCopyStreamGeneratorTest {

    @Test
    void formatsPostgresTextCopyRowsWithEscapingAndNulls() {
        var gen = CsvCopyStreamGenerator.postgresText();
        String row = gen.formatRow(Arrays.asList(1, "a\tb\nc\\d", null));
        assertEquals("1\ta\\tb\\nc\\\\d\t\\N\n", row);
    }

    @Test
    void formatsRfc4180CsvRowsWithQuoting() {
        var gen = CsvCopyStreamGenerator.csvRfc4180();
        String row = gen.formatRow(List.of("id1", "hello, \"world\"", 42));
        assertEquals("id1,\"hello, \"\"world\"\"\",42\n", row);
    }

    @Test
    void supportsCustomNullMarker() {
        var gen = new CsvCopyStreamGenerator(CsvCopyStreamGenerator.Format.CSV_RFC4180, "NULL");
        assertEquals("1,NULL\n", gen.formatRow(Arrays.asList(1, null)));
    }
}
