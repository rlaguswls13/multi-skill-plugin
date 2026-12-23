package com.msp.bin.pdfinspect;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class PdfHeaderMetaInspectorTest {

    @Test
    void inspectsVersionPageCountXrefAndMetadata() {
        String pdf = """
                %PDF-1.7
                1 0 obj << /Type /Pages /Count 3 >> endobj
                2 0 obj << /Title (Architecture Spec) /Author (MSP Team) >> endobj
                xref
                0 3
                trailer << /Size 3 >>
                %%EOF
                """;
        var summary = PdfHeaderMetaInspector.inspect(pdf.getBytes(StandardCharsets.ISO_8859_1));
        assertEquals("1.7", summary.pdfVersion());
        assertEquals(3, summary.pageCount());
        assertTrue(summary.hasXref());
        assertTrue(summary.hasEof());
        assertEquals(Optional.of("Architecture Spec"), summary.title());
        assertEquals(Optional.of("MSP Team"), summary.author());
    }

    @Test
    void countsIndividualPageObjectsWhenPagesCountMissing() {
        String pdf = "%PDF-1.4\n<< /Type /Page >>\n<< /Type /Page >>\n%%EOF";
        var summary = PdfHeaderMetaInspector.inspect(pdf.getBytes(StandardCharsets.ISO_8859_1));
        assertEquals(2, summary.pageCount());
        assertFalse(summary.hasXref());
    }

    @Test
    void rejectsNonPdfBytes() {
        assertThrows(IllegalArgumentException.class,
                () -> PdfHeaderMetaInspector.inspect("hello".getBytes(StandardCharsets.US_ASCII)));
    }
}
