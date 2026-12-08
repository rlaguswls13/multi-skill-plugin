package com.msp.csvschema;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.StringReader;

import static org.junit.jupiter.api.Assertions.*;

class CsvSchemaValidatorTest {

    @Test
    @DisplayName("Valid CSV passes all schema constraints")
    void testValidCsv() throws Exception {
        String csv = "id,name,email,age\n"
                + "1,Alice,alice@example.com,25\n"
                + "2,Bob,bob@example.com,30\n";

        CsvSchema schema = CsvSchema.builder()
                .column("id", DataType.INTEGER, true)
                .column("name", DataType.STRING, true)
                .column("email", DataType.EMAIL, true)
                .column(ColumnRule.builder("age", DataType.INTEGER).range(1, 120).required(true).build())
                .build();

        ValidationReport report = CsvSchemaValidator.validate(new StringReader(csv), schema);
        assertTrue(report.isValid());
        assertEquals(0, report.errorCount());
        assertEquals(2, report.totalRows());
    }

    @Test
    @DisplayName("Invalid CSV produces detailed row-level error report")
    void testInvalidCsv() throws Exception {
        String csv = "id,name,email,age\n"
                + "1,Alice,not-an-email,25\n"
                + "NaN,Bob,bob@example.com,150\n" // invalid int, age > 120
                + ",Charlie,charlie@example.com,30\n"; // missing required id

        CsvSchema schema = CsvSchema.builder()
                .column("id", DataType.INTEGER, true)
                .column("name", DataType.STRING, true)
                .column("email", DataType.EMAIL, true)
                .column(ColumnRule.builder("age", DataType.INTEGER).range(1, 120).required(true).build())
                .build();

        ValidationReport report = CsvSchemaValidator.validate(new StringReader(csv), schema);
        assertFalse(report.isValid());
        assertEquals(4, report.errorCount());

        // Check error row numbers
        assertTrue(report.errors().stream().anyMatch(e -> e.rowNumber() == 2 && e.columnName().equals("email")));
        assertTrue(report.errors().stream().anyMatch(e -> e.rowNumber() == 3 && e.columnName().equals("id")));
        assertTrue(report.errors().stream().anyMatch(e -> e.rowNumber() == 3 && e.columnName().equals("age")));
        assertTrue(report.errors().stream().anyMatch(e -> e.rowNumber() == 4 && e.columnName().equals("id")));
    }

    @Test
    @DisplayName("Validate DECIMAL range, DATE format, and custom regex rules")
    void testDecimalDateAndRegexValidation() throws Exception {
        String csv = "code,amount,created_at\n"
                + "ORD-001,10.50,2026-01-15\n"
                + "BAD,0.50,2026-99-99\n"
                + "ORD-003,150.00,2026-02-20\n"
                + "ORD-004,not-decimal,2026-03-01\n";

        CsvSchema schema = CsvSchema.builder()
                .column(ColumnRule.builder("code", DataType.STRING).required(true).regex("^ORD-\\d{3}$").build())
                .column(ColumnRule.builder("amount", DataType.DECIMAL).required(true).range(1.0, 100.0).build())
                .column(ColumnRule.builder("created_at", DataType.DATE).required(true).build())
                .build();

        ValidationReport report = CsvSchemaValidator.validate(new StringReader(csv), schema);
        assertFalse(report.isValid());
        assertEquals(4, report.totalRows());
        assertEquals(5, report.errorCount());

        assertTrue(report.errors().stream().anyMatch(e -> e.rowNumber() == 3 && e.columnName().equals("code")));
        assertTrue(report.errors().stream().anyMatch(e -> e.rowNumber() == 3 && e.columnName().equals("amount") && e.message().contains("less than minimum")));
        assertTrue(report.errors().stream().anyMatch(e -> e.rowNumber() == 3 && e.columnName().equals("created_at")));
        assertTrue(report.errors().stream().anyMatch(e -> e.rowNumber() == 4 && e.columnName().equals("amount") && e.message().contains("greater than maximum")));
        assertTrue(report.errors().stream().anyMatch(e -> e.rowNumber() == 5 && e.columnName().equals("amount") && e.message().contains("Invalid decimal")));
    }

    @Test
    @DisplayName("Optional blank values, quoted commas, blank lines, and case-insensitive headers")
    void testOptionalBlankFieldsAndQuotedCommas() throws Exception {
        String csv = "ID,FULL_NAME,SCORE\n"
                + "1,\"Smith, John\",\n"
                + "\n"
                + "2,\"Doe, Jane\",99.5\n";

        CsvSchema schema = CsvSchema.builder()
                .column("id", DataType.INTEGER, true)
                .column("full_name", DataType.STRING, true)
                .column("score", DataType.DECIMAL, false)
                .build();

        ValidationReport report = CsvSchemaValidator.validate(new StringReader(csv), schema);
        assertTrue(report.isValid());
        assertEquals(0, report.errorCount());
    }

    @Test
    @DisplayName("Empty input returns valid zero-row report and missing required column is flagged")
    void testEmptyInputAndMissingRequiredColumn() throws Exception {
        CsvSchema schema = CsvSchema.builder()
                .column("id", DataType.INTEGER, true)
                .column("required_col", DataType.STRING, true)
                .column("optional_col", DataType.STRING, false)
                .build();

        ValidationReport emptyReport = CsvSchemaValidator.validate(new StringReader(""), schema);
        assertTrue(emptyReport.isValid());
        assertEquals(0, emptyReport.totalRows());

        String missingColCsv = "id\n1\n2\n";
        ValidationReport missingReport = CsvSchemaValidator.validate(new StringReader(missingColCsv), schema);
        assertFalse(missingReport.isValid());
        assertEquals(2, missingReport.errorCount());
        assertTrue(missingReport.errors().stream().allMatch(e -> e.columnName().equals("required_col") && e.message().contains("Missing required column")));
    }

    @Test
    @DisplayName("Null arguments throw NullPointerException")
    void testNullArguments() {
        CsvSchema schema = CsvSchema.builder().build();
        assertThrows(NullPointerException.class, () -> CsvSchemaValidator.validate(null, schema));
        assertThrows(NullPointerException.class, () -> CsvSchemaValidator.validate(new StringReader(""), null));
        assertThrows(NullPointerException.class, () -> ColumnRule.builder(null, DataType.STRING).build());
        assertThrows(NullPointerException.class, () -> ColumnRule.builder("col", null).build());
        assertThrows(NullPointerException.class, () -> CsvSchema.builder().column(null));
    }
}
