package com.msp.text.mdlinks;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Extracts links, images, and heading anchors from Markdown documents and audits
 * broken internal {@code #anchor} references and empty targets.
 */
public final class MarkdownLinkAuditor {

    public record LinkRef(String text, String target, boolean image) {}

    public record AuditReport(
            List<LinkRef> links,
            Set<String> headingSlugs,
            List<LinkRef> brokenAnchors,
            List<LinkRef> emptyTargets) {
        public boolean isHealthy() {
            return brokenAnchors.isEmpty() && emptyTargets.isEmpty();
        }
    }

    private static final Pattern HEADING_PATTERN = Pattern.compile("(?m)^#{1,6}\\s+(.+?)(?:\\s+#+)?$");
    private static final Pattern LINK_PATTERN = Pattern.compile("(!?)\\[([^\\]]*)]\\(([^)]*)\\)");

    private MarkdownLinkAuditor() {}

    public static AuditReport audit(String markdown) {
        Objects.requireNonNull(markdown, "markdown cannot be null");
        Set<String> slugs = new LinkedHashSet<>();
        Matcher hm = HEADING_PATTERN.matcher(markdown);
        while (hm.find()) {
            slugs.add(slugify(hm.group(1)));
        }

        List<LinkRef> links = new ArrayList<>();
        List<LinkRef> brokenAnchors = new ArrayList<>();
        List<LinkRef> emptyTargets = new ArrayList<>();

        Matcher lm = LINK_PATTERN.matcher(markdown);
        while (lm.find()) {
            boolean isImg = "!".equals(lm.group(1));
            String text = lm.group(2);
            String target = lm.group(3).trim();
            LinkRef ref = new LinkRef(text, target, isImg);
            links.add(ref);
            if (target.isEmpty()) {
                emptyTargets.add(ref);
            } else if (target.startsWith("#")) {
                String anchor = target.substring(1).toLowerCase(Locale.ROOT);
                if (!slugs.contains(anchor)) {
                    brokenAnchors.add(ref);
                }
            }
        }
        return new AuditReport(
                List.copyOf(links),
                Set.copyOf(slugs),
                List.copyOf(brokenAnchors),
                List.copyOf(emptyTargets));
    }

    public static String slugify(String heading) {
        return heading.trim()
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^\\p{L}\\p{Nd}\\s-]", "")
                .replaceAll("\\s+", "-");
    }
}
