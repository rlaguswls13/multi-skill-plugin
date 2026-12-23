package com.msp.fmt.securitytxt;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

/**
 * Pure Java 21 parser, formatter, and RFC 9116 validator for robots.txt, humans.txt, and security.txt files.
 */
public final class SecurityTxtCodec {

    public record Entry(String key, String value) {
        public Entry {
            Objects.requireNonNull(key, "key must not be null");
            Objects.requireNonNull(value, "value must not be null");
            if (key.isBlank()) {
                throw new IllegalArgumentException("key must not be blank");
            }
        }
    }

    public record Document(List<Entry> entries) {
        public Document {
            entries = List.copyOf(entries);
        }

        public List<String> values(String key) {
            String target = key.toLowerCase(Locale.ROOT);
            List<String> out = new ArrayList<>();
            for (Entry e : entries) {
                if (e.key().toLowerCase(Locale.ROOT).equals(target)) {
                    out.add(e.value());
                }
            }
            return List.copyOf(out);
        }

        public Optional<String> first(String key) {
            String target = key.toLowerCase(Locale.ROOT);
            return entries.stream()
                    .filter(e -> e.key().toLowerCase(Locale.ROOT).equals(target))
                    .map(Entry::value)
                    .findFirst();
        }
    }

    private SecurityTxtCodec() {
    }

    public static Document parse(String content) {
        Objects.requireNonNull(content, "content must not be null");
        List<Entry> entries = new ArrayList<>();
        for (String rawLine : content.split("\\R")) {
            String line = rawLine.trim();
            if (line.isEmpty() || line.startsWith("#")) {
                continue;
            }
            int colon = line.indexOf(':');
            if (colon <= 0) {
                continue;
            }
            String key = line.substring(0, colon).trim();
            String value = line.substring(colon + 1).trim();
            if (!key.isEmpty()) {
                entries.add(new Entry(key, value));
            }
        }
        return new Document(entries);
    }

    public static String format(List<Entry> entries) {
        Objects.requireNonNull(entries, "entries must not be null");
        StringBuilder sb = new StringBuilder();
        for (Entry e : entries) {
            sb.append(e.key()).append(": ").append(e.value()).append('\n');
        }
        return sb.toString();
    }

    public static List<String> validateSecurityTxt(Document doc) {
        Objects.requireNonNull(doc, "doc must not be null");
        List<String> errors = new ArrayList<>();
        if (doc.values("Contact").isEmpty()) {
            errors.add("Missing required Contact field (RFC 9116)");
        }
        if (doc.values("Expires").isEmpty()) {
            errors.add("Missing required Expires field (RFC 9116)");
        }
        for (String contact : doc.values("Contact")) {
            if (!contact.startsWith("mailto:") && !contact.startsWith("https://") && !contact.startsWith("tel:")) {
                errors.add("Contact should use mailto:, https://, or tel: URI: " + contact);
            }
        }
        return List.copyOf(errors);
    }
}
