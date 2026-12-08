package com.msp.excel;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.*;

class FastExcelReaderTest {

    @Test
    @DisplayName("Read simple table rows from pure in-memory generated .xlsx")
    void testReadRows() throws IOException {
        List<List<String>> inputData = List.of(
                List.of("ID", "Name", "Score"),
                List.of("1", "Alice", "95.5"),
                List.of("2", "Bob", "88.0"),
                List.of("3", "Charlie", "100.0")
        );

        byte[] xlsxBytes = FastExcelWriter.createXlsx(inputData);
        assertNotNull(xlsxBytes);
        assertTrue(xlsxBytes.length > 0);

        List<ExcelRow> rows = FastExcelReader.readRows(xlsxBytes);
        assertEquals(4, rows.size());

        // Header check
        ExcelRow header = rows.get(0);
        assertEquals(1, header.rowNumber());
        assertEquals(3, header.size());
        assertEquals("ID", header.getCell(0));
        assertEquals("Name", header.getCell(1));
        assertEquals("Score", header.getCell(2));

        // Row 2 check
        ExcelRow row2 = rows.get(1);
        assertEquals(2, row2.rowNumber());
        assertEquals("1", row2.getCell(0));
        assertEquals("Alice", row2.getCell(1));
        assertEquals("95.5", row2.getCell(2));

        // Out of bound check
        assertEquals("", row2.getCell(99));
    }

    @Test
    @DisplayName("XML special characters, null cells, and multi-letter columns (AA, AB) round-trip cleanly")
    void testXmlEscapingAndMultiLetterColumns() throws IOException {
        List<String> wideRow = new ArrayList<>();
        for (int i = 0; i < 28; i++) {
            wideRow.add("Col" + i);
        }
        List<String> specialRow = Arrays.asList("A & B", "<tag>", "\"quoted\" & 'single'", null);

        byte[] xlsx = FastExcelWriter.createXlsx(List.of(wideRow, specialRow));
        List<ExcelRow> rows = FastExcelReader.readRows(xlsx);

        assertEquals(2, rows.size());
        assertEquals(28, rows.get(0).size());
        assertEquals("Col26", rows.get(0).getCell(26)); // AA1
        assertEquals("Col27", rows.get(0).getCell(27)); // AB1

        assertEquals("A & B", rows.get(1).getCell(0));
        assertEquals("<tag>", rows.get(1).getCell(1));
        assertEquals("\"quoted\" & 'single'", rows.get(1).getCell(2));
        assertEquals("", rows.get(1).getCell(3));
    }

    @Test
    @DisplayName("SharedStrings, boolean cells, numeric values, and sparse column gaps are parsed accurately")
    void testSharedStringsBooleanAndSparseCells() throws IOException {
        String sharedStringsXml = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
                + "<sst xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">"
                + "<si><t>Hello</t></si>"
                + "<si><t>World</t></si>"
                + "</sst>";
        String sheetXml = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
                + "<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">"
                + "<sheetData>"
                + "<row r=\"1\">"
                + "<c r=\"A1\" t=\"s\"><v>0</v></c>"
                + "<c r=\"C1\" t=\"b\"><v>1</v></c>"
                + "<c r=\"D1\" t=\"b\"><v>0</v></c>"
                + "<c r=\"E1\"><v>42.5</v></c>"
                + "<c r=\"F1\" t=\"s\"><v>1</v></c>"
                + "</row>"
                + "</sheetData>"
                + "</worksheet>";

        byte[] zipBytes = buildZip(
                new String[]{"xl/sharedStrings.xml", "xl/worksheets/sheet1.xml"},
                new String[]{sharedStringsXml, sheetXml}
        );

        List<ExcelRow> rows = FastExcelReader.readRows(zipBytes);
        assertEquals(1, rows.size());
        ExcelRow r = rows.get(0);
        assertEquals(1, r.rowNumber());
        assertEquals("Hello", r.getCell(0));
        assertEquals("", r.getCell(1)); // sparse gap B1
        assertEquals("true", r.getCell(2));
        assertEquals("false", r.getCell(3));
        assertEquals("42.5", r.getCell(4));
        assertEquals("World", r.getCell(5));
    }

    @Test
    @DisplayName("Empty workbook and zip without worksheet return empty row list")
    void testEmptyWorkbookAndMissingSheet() throws IOException {
        byte[] emptyXlsx = FastExcelWriter.createXlsx(List.of());
        assertTrue(FastExcelReader.readRows(emptyXlsx).isEmpty());

        byte[] noSheetZip = buildZip(new String[]{"dummy.txt"}, new String[]{"no sheet here"});
        assertTrue(FastExcelReader.readRows(noSheetZip).isEmpty());
    }

    @Test
    @DisplayName("ExcelRow enforces non-null cells, immutability, and negative index boundary")
    void testExcelRowBoundariesAndImmutability() {
        assertThrows(NullPointerException.class, () -> new ExcelRow(1, null));

        ExcelRow row = new ExcelRow(1, List.of("X", "Y"));
        assertEquals("", row.getCell(-1));
        assertEquals("X", row.getCell(0));
        assertEquals("", row.getCell(2));
        assertThrows(UnsupportedOperationException.class, () -> row.cells().add("Z"));
    }

    @Test
    @DisplayName("Null InputStream throws NullPointerException and malformed sheet XML throws IOException")
    void testNullInputAndMalformedXml() throws IOException {
        assertThrows(NullPointerException.class, () -> FastExcelReader.readRows((InputStream) null));

        byte[] brokenXmlZip = buildZip(
                new String[]{"xl/worksheets/sheet1.xml"},
                new String[]{"<worksheet><sheetData><row><c><v>unclosed"}
        );
        assertThrows(IOException.class, () -> FastExcelReader.readRows(brokenXmlZip));
    }

    private static byte[] buildZip(String[] names, String[] contents) throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (ZipOutputStream zos = new ZipOutputStream(baos)) {
            for (int i = 0; i < names.length; i++) {
                zos.putNextEntry(new ZipEntry(names[i]));
                zos.write(contents[i].getBytes(StandardCharsets.UTF_8));
                zos.closeEntry();
            }
        }
        return baos.toByteArray();
    }
}
