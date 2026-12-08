package com.msp.http.contentdisp;

import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class ContentDispositionTest {

    @Test
    void buildsAndRoundTripsUtf8AttachmentWithAsciiFallback() {
        ContentDisposition cd = ContentDisposition.attachment("2026년_매출보고서 (최종).pdf");
        String header = cd.toHeaderValue();

        assertTrue(header.startsWith("attachment; filename=\""));
        assertTrue(header.contains("filename*=UTF-8''"));

        ContentDisposition parsed = ContentDisposition.parse(header);
        assertEquals(DispositionType.ATTACHMENT, parsed.type());
        assertEquals(Optional.of("2026년_매출보고서 (최종).pdf"), parsed.effectiveFilename());
        assertEquals("2026년_매출보고서 (최종).pdf", parsed.filenameExt());
        assertTrue(parsed.filename().endsWith(".pdf"));
    }

    @Test
    void buildsPlainAsciiInlineWithoutRedundantFilenameStar() {
        ContentDisposition cd = ContentDisposition.inline("invoice-2026.pdf");
        assertEquals("inline; filename=\"invoice-2026.pdf\"", cd.toHeaderValue());
        assertNull(cd.filenameExt());
        assertEquals(Optional.of("invoice-2026.pdf"), cd.effectiveFilename());
    }

    @Test
    void prioritizesFilenameStarOverAsciiFallbackPerRfc6266() {
        String header = "attachment; filename=\"fallback.txt\"; filename*=UTF-8''%E2%82%AC%20rates.txt";
        ContentDisposition parsed = ContentDisposition.parse(header);

        assertEquals(DispositionType.ATTACHMENT, parsed.type());
        assertEquals("fallback.txt", parsed.filename());
        assertEquals("€ rates.txt", parsed.filenameExt());
        assertEquals(Optional.of("€ rates.txt"), parsed.effectiveFilename());
    }

    @Test
    void parsesFormDataWithEscapedQuotesAndStripsPathTraversalInSafeBasename() {
        String header = "form-data; name=\"upload\"; filename=\"../../etc/\\\"secret\\\".csv\"";
        ContentDisposition parsed = ContentDisposition.parse(header);

        assertEquals(DispositionType.FORM_DATA, parsed.type());
        assertEquals("upload", parsed.name());
        assertEquals("../../etc/\"secret\".csv", parsed.filename());
        assertEquals(Optional.of("\"secret\".csv"), parsed.safeBasename());
    }

    @Test
    void decodesIso88591ExtendedFilename() {
        String header = "attachment; filename*=ISO-8859-1'en'%A3%20rates.pdf";
        ContentDisposition parsed = ContentDisposition.parse(header);

        assertEquals(Optional.of("£ rates.pdf"), parsed.effectiveFilename());
    }

    @Test
    void rejectsHeaderInjectionAndMalformedHeaders() {
        assertThrows(IllegalArgumentException.class, () -> ContentDisposition.attachment("evil\r\nX-Injected: 1"));
        assertThrows(IllegalArgumentException.class, () -> ContentDisposition.parse(""));
        assertThrows(IllegalArgumentException.class, () -> ContentDisposition.parse("unknown; filename=\"a.txt\""));
        assertThrows(IllegalArgumentException.class, () -> ContentDisposition.parse("attachment; filename=\"unterminated"));
        assertThrows(IllegalArgumentException.class, () -> ContentDisposition.parse("attachment; filename*=UTF-8''%ZZ"));
    }
}
