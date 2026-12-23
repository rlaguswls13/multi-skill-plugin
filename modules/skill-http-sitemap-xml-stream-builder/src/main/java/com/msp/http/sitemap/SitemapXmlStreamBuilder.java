package com.msp.http.sitemap;

import java.io.IOException;
import java.io.StringWriter;
import java.io.Writer;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Streaming XML builder for sitemaps.org 0.9 sitemap.xml and sitemapindex.xml documents.
 */
public final class SitemapXmlStreamBuilder {

    public static final int MAX_URLS_PER_SITEMAP = 50_000;

    public record UrlEntry(String loc, String lastmod, String changefreq, Double priority) {
        public UrlEntry {
            Objects.requireNonNull(loc, "loc must not be null");
            if (priority != null && (priority < 0.0 || priority > 1.0)) {
                throw new IllegalArgumentException("priority must be in [0.0, 1.0]: " + priority);
            }
        }
    }

    public record SitemapRef(String loc, String lastmod) {
        public SitemapRef {
            Objects.requireNonNull(loc, "loc must not be null");
        }
    }

    private SitemapXmlStreamBuilder() {
    }

    public static String buildUrlSet(List<UrlEntry> entries) {
        StringWriter sw = new StringWriter();
        try {
            writeUrlSet(entries, sw);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        return sw.toString();
    }

    public static void writeUrlSet(List<UrlEntry> entries, Writer out) throws IOException {
        Objects.requireNonNull(entries, "entries must not be null");
        if (entries.size() > MAX_URLS_PER_SITEMAP) {
            throw new IllegalArgumentException("Sitemap exceeds 50,000 URL limit: " + entries.size());
        }
        out.write("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
        out.write("<urlset xmlns=\"http://www.sitemaps.org/schemas/sitemap/0.9\">\n");
        for (UrlEntry e : entries) {
            out.write("  <url>\n");
            out.write("    <loc>");
            out.write(escapeXml(e.loc()));
            out.write("</loc>\n");
            if (e.lastmod() != null && !e.lastmod().isBlank()) {
                out.write("    <lastmod>");
                out.write(escapeXml(e.lastmod()));
                out.write("</lastmod>\n");
            }
            if (e.changefreq() != null && !e.changefreq().isBlank()) {
                out.write("    <changefreq>");
                out.write(escapeXml(e.changefreq()));
                out.write("</changefreq>\n");
            }
            if (e.priority() != null) {
                out.write("    <priority>");
                out.write(String.format(Locale.ROOT, "%.1f", e.priority()));
                out.write("</priority>\n");
            }
            out.write("  </url>\n");
        }
        out.write("</urlset>\n");
    }

    public static String buildSitemapIndex(List<SitemapRef> refs) {
        StringWriter sw = new StringWriter();
        try {
            writeSitemapIndex(refs, sw);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        return sw.toString();
    }

    public static void writeSitemapIndex(List<SitemapRef> refs, Writer out) throws IOException {
        Objects.requireNonNull(refs, "refs must not be null");
        out.write("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
        out.write("<sitemapindex xmlns=\"http://www.sitemaps.org/schemas/sitemap/0.9\">\n");
        for (SitemapRef ref : refs) {
            out.write("  <sitemap>\n");
            out.write("    <loc>");
            out.write(escapeXml(ref.loc()));
            out.write("</loc>\n");
            if (ref.lastmod() != null && !ref.lastmod().isBlank()) {
                out.write("    <lastmod>");
                out.write(escapeXml(ref.lastmod()));
                out.write("</lastmod>\n");
            }
            out.write("  </sitemap>\n");
        }
        out.write("</sitemapindex>\n");
    }

    private static String escapeXml(String s) {
        return s.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&apos;");
    }
}
