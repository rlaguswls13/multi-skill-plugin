package com.msp.bin.pdfinspect;

import java.nio.charset.StandardCharsets;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Lightweight PDF header version, page count, xref/trailer, and metadata dictionary inspector.
 */
public final class PdfHeaderMetaInspector {

    private static final Pattern HEADER = Pattern.compile("^%PDF-(\\d+\\.\\d+)");
    private static final Pattern PAGE_OBJ = Pattern.compile("/Type\\s*/Page\\b(?!s)");
    private static final Pattern COUNT_OBJ = Pattern.compile("/Type\\s*/Pages\\b[^\\x00]*?/Count\\s+(\\d+)");

    public record PdfSummary(
            String pdfVersion,
            int pageCount,
            boolean hasXref,
            boolean hasEof,
            Optional<String> title,
            Optional<String> author
    ) {
    }

    private PdfHeaderMetaInspector() {
    }

    public static PdfSummary inspect(byte[] pdfBytes) {
        Objects.requireNonNull(pdfBytes, "pdfBytes must not be null");
        String text = new String(pdfBytes, StandardCharsets.ISO_8859_1);
        Matcher hm = HEADER.matcher(text);
        if (!hm.find()) {
            throw new IllegalArgumentException("Not a valid PDF header (%PDF-x.y missing)");
        }
        String version = hm.group(1);
        int pageCount = 0;
        Matcher cm = COUNT_OBJ.matcher(text);
        if (cm.find()) {
            pageCount = Integer.parseInt(cm.group(1));
        } else {
            Matcher pm = PAGE_OBJ.matcher(text);
            while (pm.find()) pageCount++;
        }
        boolean hasXref = text.contains("xref") || text.contains("/Type /XRef");
        boolean hasEof = text.contains("%%EOF");
        return new PdfSummary(
                version,
                pageCount,
                hasXref,
                hasEof,
                extractInfoString(text, "Title"),
                extractInfoString(text, "Author")
        );
    }

    private static Optional<String> extractInfoString(String text, String key) {
        Pattern p = Pattern.compile("/" + key + "\\s*\\(([^)]*)\\)");
        Matcher m = p.matcher(text);
        return m.find() ? Optional.of(m.group(1)) : Optional.empty();
    }
}
