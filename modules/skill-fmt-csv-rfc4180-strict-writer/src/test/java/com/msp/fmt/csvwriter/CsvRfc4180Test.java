package com.msp.fmt.csvwriter;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CsvRfc4180Test {

    @Test
    void writesRfc4180QuotingWithCrlfLineEndings() {
        List<List<String>> rows = List.of(
                List.of("name", "note"),
                List.of("Alice, Jr.", "Said \"hello\"\r\nsecond line")
        );

        String csv = CsvWriter.write(rows);
        assertEquals("name,note\r\n\"Alice, Jr.\",\"Said \"\"hello\"\"\r\nsecond line\"\r\n", csv);
    }

    @Test
    void neutralizesAllSixFormulaInjectionPrefixes() {
        List<List<String>> rows = List.of(
                List.of("=CMD|' /C calc'!A0", "+1+1", "-2+3", "@SUM(1+1)", "\tcmd", "\rcmd")
        );

        String csv = CsvWriter.write(rows, CsvOptions.rfc4180Safe());
        List<List<String>> parsed = CsvParser.parse(csv);

        assertEquals(List.of(
                "'=CMD|' /C calc'!A0",
                "'+1+1",
                "'-2+3",
                "'@SUM(1+1)",
                "'\tcmd",
                "'\rcmd"
        ), parsed.get(0));
    }

    @Test
    void allowsRawModeWithoutFormulaNeutralization() {
        String row = CsvWriter.writeRow(List.of("=1+1", "-42"), CsvOptions.rfc4180Raw());
        assertEquals("=1+1,-42", row);
    }

    @Test
    void supportsAlwaysQuoteAndCustomDelimiter() {
        CsvOptions opts = new CsvOptions(';', "\n", true, true);
        String csv = CsvWriter.write(List.of(List.of("a", "=b")), opts);
        assertEquals("\"a\";\"'=b\"\n", csv);
    }

    @Test
    void parsesMultilineQuotedFieldsAndTrailingEmptyCells() {
        String csv = "id,bio,extra\r\n1,\"Line1\r\nLine2 with \"\"quotes\"\"\",\r\n";
        List<List<String>> rows = CsvParser.parse(csv);

        assertEquals(2, rows.size());
        assertEquals(List.of("id", "bio", "extra"), rows.get(0));
        assertEquals(List.of("1", "Line1\r\nLine2 with \"quotes\"", ""), rows.get(1));
    }

    @Test
    void rejectsMalformedQuotesInStrictParser() {
        assertThrows(CsvParseException.class, () -> CsvParser.parse("\"unclosed"));
        assertThrows(CsvParseException.class, () -> CsvParser.parse("\"abc\"x,2"));
        assertThrows(CsvParseException.class, () -> CsvParser.parse("a\"b,c"));
    }
}
