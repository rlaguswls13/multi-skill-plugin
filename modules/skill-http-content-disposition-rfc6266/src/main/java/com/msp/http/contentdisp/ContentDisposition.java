package com.msp.http.contentdisp;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Pure Java 21 RFC 6266 / RFC 5987 {@code Content-Disposition} header builder and parser.
 * Supports {@code inline}, {@code attachment}, {@code form-data}, ASCII {@code filename="..."} fallback,
 * and UTF-8 {@code filename*=UTF-8''...} percent-encoding with header-injection protection.
 */
public record ContentDisposition(
        DispositionType type,
        String filename,
        String filenameExt,
        String name,
        Map<String, String> extraParameters
) {

    public ContentDisposition {
        Objects.requireNonNull(type, "type must not be null");
        rejectHeaderInjection("filename", filename);
        rejectHeaderInjection("filenameExt", filenameExt);
        rejectHeaderInjection("name", name);
        extraParameters = extraParameters == null
                ? Map.of()
                : Collections.unmodifiableMap(new LinkedHashMap<>(extraParameters));
    }

    /**
     * Creates an {@code attachment} disposition with automatic ASCII fallback and UTF-8 {@code filename*}
     * whenever the filename contains non-ASCII or RFC 5987 special characters.
     */
    public static ContentDisposition attachment(String filename) {
        return withSmartFilename(DispositionType.ATTACHMENT, filename);
    }

    public static ContentDisposition attachment() {
        return new ContentDisposition(DispositionType.ATTACHMENT, null, null, null, Map.of());
    }

    /**
     * Creates an {@code inline} disposition with automatic ASCII fallback and UTF-8 {@code filename*}.
     */
    public static ContentDisposition inline(String filename) {
        return withSmartFilename(DispositionType.INLINE, filename);
    }

    public static ContentDisposition inline() {
        return new ContentDisposition(DispositionType.INLINE, null, null, null, Map.of());
    }

    public static Builder builder(DispositionType type) {
        return new Builder(type);
    }

    private static ContentDisposition withSmartFilename(DispositionType type, String rawFilename) {
        Objects.requireNonNull(rawFilename, "filename must not be null");
        rejectHeaderInjection("filename", rawFilename);
        if (rawFilename.isEmpty()) {
            throw new IllegalArgumentException("filename must not be empty");
        }
        boolean asciiSafe = isPlainAsciiFilename(rawFilename);
        if (asciiSafe) {
            return new ContentDisposition(type, rawFilename, null, null, Map.of());
        }
        String asciiFallback = toAsciiFallback(rawFilename);
        return new ContentDisposition(type, asciiFallback, rawFilename, null, Map.of());
    }

    /**
     * Returns the effective filename per RFC 6266 §4.3: {@code filename*} takes precedence over {@code filename}.
     */
    public Optional<String> effectiveFilename() {
        if (filenameExt != null && !filenameExt.isEmpty()) {
            return Optional.of(filenameExt);
        }
        if (filename != null && !filename.isEmpty()) {
            return Optional.of(filename);
        }
        return Optional.empty();
    }

    /**
     * Returns the effective filename stripped of any path separators ({@code /} or {@code \}) to prevent
     * directory traversal when saving uploaded or downloaded files.
     */
    public Optional<String> safeBasename() {
        return effectiveFilename().map(fn -> {
            int slash = Math.max(fn.lastIndexOf('/'), fn.lastIndexOf('\\'));
            String base = slash >= 0 ? fn.substring(slash + 1) : fn;
            return base.replace("\0", "");
        }).filter(s -> !s.isEmpty() && !".".equals(s) && !"..".equals(s));
    }

    /**
     * Formats this disposition into an RFC 6266 / RFC 5987 compliant HTTP header value.
     */
    public String toHeaderValue() {
        StringBuilder sb = new StringBuilder(type.token());
        if (name != null) {
            sb.append("; name=\"").append(escapeQuotedString(name)).append('"');
        }
        if (filename != null) {
            sb.append("; filename=\"").append(escapeQuotedString(filename)).append('"');
        }
        if (filenameExt != null) {
            sb.append("; filename*=").append(Rfc5987Codec.encodeUtf8(filenameExt));
        }
        for (Map.Entry<String, String> entry : extraParameters.entrySet()) {
            sb.append("; ").append(entry.getKey()).append("=\"")
                    .append(escapeQuotedString(entry.getValue())).append('"');
        }
        return sb.toString();
    }

    /**
     * Parses an HTTP {@code Content-Disposition} header value per RFC 6266 / RFC 5987.
     */
    public static ContentDisposition parse(String headerValue) {
        if (headerValue == null || headerValue.isBlank()) {
            throw new IllegalArgumentException("Content-Disposition header must not be blank");
        }
        rejectHeaderInjection("headerValue", headerValue);

        int len = headerValue.length();
        int idx = skipSpaces(headerValue, 0);
        int semi = findNextUnquoted(headerValue, idx, ';');
        String rawType = (semi < 0 ? headerValue.substring(idx) : headerValue.substring(idx, semi)).trim();
        DispositionType dispositionType = DispositionType.fromToken(rawType);

        String filename = null;
        String filenameExt = null;
        String name = null;
        Map<String, String> extras = new LinkedHashMap<>();

        int pos = semi;
        while (pos >= 0 && pos < len) {
            pos = skipSpaces(headerValue, pos + 1);
            if (pos >= len) {
                break;
            }
            int eq = headerValue.indexOf('=', pos);
            if (eq < 0) {
                throw new IllegalArgumentException("Malformed Content-Disposition parameter near index " + pos);
            }
            String paramName = headerValue.substring(pos, eq).trim().toLowerCase(Locale.ROOT);
            if (paramName.isEmpty()) {
                throw new IllegalArgumentException("Empty parameter name in Content-Disposition");
            }

            int valStart = skipSpaces(headerValue, eq + 1);
            String paramValue;
            int nextSemi;

            if (valStart < len && headerValue.charAt(valStart) == '"') {
                StringBuilder unescaped = new StringBuilder();
                int i = valStart + 1;
                boolean closed = false;
                while (i < len) {
                    char c = headerValue.charAt(i);
                    if (c == '\\' && i + 1 < len) {
                        unescaped.append(headerValue.charAt(i + 1));
                        i += 2;
                    } else if (c == '"') {
                        closed = true;
                        i++;
                        break;
                    } else {
                        unescaped.append(c);
                        i++;
                    }
                }
                if (!closed) {
                    throw new IllegalArgumentException("Unterminated quoted-string in Content-Disposition");
                }
                paramValue = unescaped.toString();
                nextSemi = findNextUnquoted(headerValue, i, ';');
            } else {
                nextSemi = findNextUnquoted(headerValue, valStart, ';');
                paramValue = (nextSemi < 0
                        ? headerValue.substring(valStart)
                        : headerValue.substring(valStart, nextSemi)).trim();
            }

            switch (paramName) {
                case "filename" -> filename = paramValue;
                case "filename*" -> filenameExt = Rfc5987Codec.decode(paramValue);
                case "name" -> name = paramValue;
                default -> extras.put(paramName, paramValue);
            }
            pos = nextSemi;
        }

        return new ContentDisposition(dispositionType, filename, filenameExt, name, extras);
    }

    private static int skipSpaces(String s, int from) {
        int i = from;
        while (i < s.length() && (s.charAt(i) == ' ' || s.charAt(i) == '\t')) {
            i++;
        }
        return i;
    }

    private static int findNextUnquoted(String s, int from, char target) {
        boolean inQuotes = false;
        for (int i = from; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\\' && inQuotes && i + 1 < s.length()) {
                i++;
                continue;
            }
            if (c == '"') {
                inQuotes = !inQuotes;
            } else if (c == target && !inQuotes) {
                return i;
            }
        }
        return -1;
    }

    private static boolean isPlainAsciiFilename(String s) {
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c < 0x20 || c > 0x7E || c == '"' || c == '\\' || c == ';') {
                return false;
            }
        }
        return true;
    }

    private static String toAsciiFallback(String s) {
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= 0x20 && c <= 0x7E && c != '"' && c != '\\' && c != ';') {
                sb.append(c);
            } else {
                sb.append('_');
            }
        }
        String collapsed = sb.toString().replaceAll("_+", "_");
        return collapsed.isEmpty() || "_".equals(collapsed) ? "download" : collapsed;
    }

    private static String escapeQuotedString(String s) {
        return s.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    private static void rejectHeaderInjection(String field, String value) {
        if (value != null && (value.indexOf('\r') >= 0 || value.indexOf('\n') >= 0)) {
            throw new IllegalArgumentException(field + " must not contain CR/LF characters");
        }
    }

    public static final class Builder {
        private final DispositionType type;
        private String filename;
        private String filenameExt;
        private String name;
        private final Map<String, String> extraParameters = new LinkedHashMap<>();

        private Builder(DispositionType type) {
            this.type = Objects.requireNonNull(type, "type must not be null");
        }

        public Builder filename(String filename) {
            this.filename = filename;
            return this;
        }

        public Builder filenameExt(String filenameExt) {
            this.filenameExt = filenameExt;
            return this;
        }

        public Builder name(String name) {
            this.name = name;
            return this;
        }

        public Builder parameter(String key, String value) {
            Objects.requireNonNull(key, "key must not be null");
            Objects.requireNonNull(value, "value must not be null");
            rejectHeaderInjection("parameter key", key);
            rejectHeaderInjection("parameter value", value);
            this.extraParameters.put(key.trim().toLowerCase(Locale.ROOT), value);
            return this;
        }

        public ContentDisposition build() {
            return new ContentDisposition(type, filename, filenameExt, name, extraParameters);
        }
    }
}
