package com.msp.msg.cloudevents;

import java.net.URI;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * Pure Java 21 codec for CNCF CloudEvents v1.0.
 *
 * <p>Supports:
 * <ul>
 *   <li>Structured-mode JSON serialization ({@link #toJson(CloudEvent)}) and parsing ({@link #fromJson(String)})</li>
 *   <li>HTTP binary-mode {@code ce-*} header mapping ({@link #toBinaryHeaders(CloudEvent)} and
 *       {@link #fromBinaryHeaders(Map, String)})</li>
 * </ul>
 */
public final class CloudEventCodec {

    public static final String STRUCTURED_CONTENT_TYPE = "application/cloudevents+json; charset=UTF-8";
    private static final String CE_PREFIX = "ce-";

    private CloudEventCodec() {
    }

    /**
     * Serializes a {@link CloudEvent} into CloudEvents v1.0 structured-mode JSON.
     */
    public static String toJson(CloudEvent event) {
        Objects.requireNonNull(event, "event must not be null");
        StringBuilder sb = new StringBuilder(256);
        sb.append('{');
        boolean first = true;

        first = appendStringField(sb, "specversion", event.specversion(), first);
        first = appendStringField(sb, "id", event.id(), first);
        first = appendStringField(sb, "source", event.source().toString(), first);
        first = appendStringField(sb, "type", event.type(), first);

        if (event.datacontenttype() != null) {
            first = appendStringField(sb, "datacontenttype", event.datacontenttype(), first);
        }
        if (event.subject() != null) {
            first = appendStringField(sb, "subject", event.subject(), first);
        }
        if (event.time() != null) {
            first = appendStringField(sb, "time", event.time().toString(), first);
        }
        for (Map.Entry<String, String> ext : event.extensions().entrySet()) {
            first = appendStringField(sb, ext.getKey(), ext.getValue(), first);
        }
        if (event.data() != null) {
            if (!first) {
                sb.append(',');
            }
            sb.append("\"data\":");
            if (isJsonContentType(event.datacontenttype()) && isValidJsonValue(event.data())) {
                sb.append(event.data().trim());
            } else {
                appendJsonString(sb, event.data());
            }
        }

        sb.append('}');
        return sb.toString();
    }

    /**
     * Parses a CloudEvents v1.0 structured-mode JSON string into a {@link CloudEvent}.
     */
    public static CloudEvent fromJson(String json) {
        if (json == null || json.isBlank()) {
            throw new IllegalArgumentException("JSON input must not be null or blank");
        }
        JsonParser parser = new JsonParser(json);
        Map<String, ParsedValue> obj = parser.parseRootObject();

        String id = requireString(obj, "id");
        String sourceStr = requireString(obj, "source");
        String specversion = requireString(obj, "specversion");
        String type = requireString(obj, "type");

        URI source;
        try {
            source = URI.create(sourceStr);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Invalid CloudEvent 'source' URI: " + sourceStr, e);
        }

        String datacontenttype = optionalString(obj, "datacontenttype");
        String subject = optionalString(obj, "subject");
        String timeStr = optionalString(obj, "time");
        Instant time = null;
        if (timeStr != null) {
            try {
                time = Instant.parse(timeStr);
            } catch (DateTimeParseException e) {
                throw new IllegalArgumentException("Invalid CloudEvent 'time' RFC 3339 timestamp: " + timeStr, e);
            }
        }

        String data = null;
        ParsedValue dataVal = obj.get("data");
        if (dataVal != null && !dataVal.isNull()) {
            data = dataVal.isString() ? dataVal.stringValue() : dataVal.rawJson();
        }

        Map<String, String> extensions = new LinkedHashMap<>();
        for (Map.Entry<String, ParsedValue> entry : obj.entrySet()) {
            String key = entry.getKey();
            if (isCoreAttribute(key)) {
                continue;
            }
            ParsedValue val = entry.getValue();
            if (!val.isNull()) {
                extensions.put(key, val.isString() ? val.stringValue() : val.rawJson());
            }
        }

        return new CloudEvent(id, source, specversion, type, datacontenttype, subject, time, data, extensions);
    }

    /**
     * Converts a {@link CloudEvent} into HTTP binary-mode {@code ce-*} headers.
     * The event payload ({@link CloudEvent#data()}) is transported in the HTTP body.
     */
    public static Map<String, String> toBinaryHeaders(CloudEvent event) {
        Objects.requireNonNull(event, "event must not be null");
        Map<String, String> headers = new LinkedHashMap<>();
        headers.put("ce-specversion", event.specversion());
        headers.put("ce-id", event.id());
        headers.put("ce-source", event.source().toString());
        headers.put("ce-type", event.type());
        if (event.datacontenttype() != null) {
            headers.put("Content-Type", event.datacontenttype());
        }
        if (event.subject() != null) {
            headers.put("ce-subject", event.subject());
        }
        if (event.time() != null) {
            headers.put("ce-time", event.time().toString());
        }
        for (Map.Entry<String, String> ext : event.extensions().entrySet()) {
            headers.put(CE_PREFIX + ext.getKey(), ext.getValue());
        }
        return Collections.unmodifiableMap(headers);
    }

    /**
     * Reconstructs a {@link CloudEvent} from HTTP binary-mode {@code ce-*} headers and body.
     * Header names are matched case-insensitively.
     */
    public static CloudEvent fromBinaryHeaders(Map<String, String> headers, String body) {
        if (headers == null || headers.isEmpty()) {
            throw new IllegalArgumentException("HTTP headers must not be null or empty");
        }
        Map<String, String> normalized = new LinkedHashMap<>();
        for (Map.Entry<String, String> entry : headers.entrySet()) {
            if (entry.getKey() != null && entry.getValue() != null) {
                normalized.put(entry.getKey().toLowerCase(Locale.ROOT), entry.getValue());
            }
        }

        String id = normalized.get("ce-id");
        String sourceStr = normalized.get("ce-source");
        String specversion = normalized.get("ce-specversion");
        String type = normalized.get("ce-type");

        if (sourceStr == null || sourceStr.isBlank()) {
            throw new IllegalArgumentException("Missing required HTTP header 'ce-source'");
        }
        URI source;
        try {
            source = URI.create(sourceStr);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Invalid 'ce-source' URI: " + sourceStr, e);
        }

        String datacontenttype = normalized.get("content-type");
        String subject = normalized.get("ce-subject");
        String timeStr = normalized.get("ce-time");
        Instant time = null;
        if (timeStr != null && !timeStr.isBlank()) {
            try {
                time = Instant.parse(timeStr);
            } catch (DateTimeParseException e) {
                throw new IllegalArgumentException("Invalid 'ce-time' RFC 3339 timestamp: " + timeStr, e);
            }
        }

        Map<String, String> extensions = new LinkedHashMap<>();
        for (Map.Entry<String, String> entry : normalized.entrySet()) {
            String key = entry.getKey();
            if (key.startsWith(CE_PREFIX)) {
                String attr = key.substring(CE_PREFIX.length());
                if (!isCoreAttribute(attr)) {
                    extensions.put(attr, entry.getValue());
                }
            }
        }

        return new CloudEvent(id, source, specversion, type, datacontenttype, subject, time, body, extensions);
    }

    private static boolean isCoreAttribute(String key) {
        return switch (key) {
            case "id", "source", "specversion", "type",
                 "datacontenttype", "subject", "time", "data" -> true;
            default -> false;
        };
    }

    private static boolean isJsonContentType(String contentType) {
        if (contentType == null) {
            return false;
        }
        String lower = contentType.toLowerCase(Locale.ROOT);
        int semi = lower.indexOf(';');
        String mediaType = (semi >= 0 ? lower.substring(0, semi) : lower).trim();
        return mediaType.equals("application/json") || mediaType.endsWith("+json");
    }

    private static boolean isValidJsonValue(String candidate) {
        String trimmed = candidate.trim();
        if (trimmed.isEmpty()) {
            return false;
        }
        char first = trimmed.charAt(0);
        if (first != '{' && first != '[') {
            return false;
        }
        try {
            JsonParser p = new JsonParser(trimmed);
            p.parseValue();
            p.skipWhitespace();
            return p.isAtEnd();
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    private static boolean appendStringField(StringBuilder sb, String key, String value, boolean first) {
        if (!first) {
            sb.append(',');
        }
        appendJsonString(sb, key);
        sb.append(':');
        appendJsonString(sb, value);
        return false;
    }

    private static void appendJsonString(StringBuilder sb, String s) {
        sb.append('"');
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\b' -> sb.append("\\b");
                case '\f' -> sb.append("\\f");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> {
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
                }
            }
        }
        sb.append('"');
    }

    private static String requireString(Map<String, ParsedValue> obj, String key) {
        ParsedValue val = obj.get(key);
        if (val == null || val.isNull() || !val.isString()) {
            throw new IllegalArgumentException("Missing or non-string required CloudEvent attribute: '" + key + "'");
        }
        return val.stringValue();
    }

    private static String optionalString(Map<String, ParsedValue> obj, String key) {
        ParsedValue val = obj.get(key);
        if (val == null || val.isNull()) {
            return null;
        }
        if (!val.isString()) {
            throw new IllegalArgumentException("Expected string for CloudEvent attribute: '" + key + "'");
        }
        return val.stringValue();
    }

    private record ParsedValue(String stringValue, String rawJson, boolean isString, boolean isNull) {
        static ParsedValue ofString(String decoded, String raw) {
            return new ParsedValue(decoded, raw, true, false);
        }

        static ParsedValue ofRaw(String raw) {
            return new ParsedValue(null, raw, false, false);
        }

        static ParsedValue ofNull() {
            return new ParsedValue(null, "null", false, true);
        }
    }

    /**
     * Minimal RFC 8259 compliant recursive-descent JSON parser (zero external dependencies).
     */
    private static final class JsonParser {
        private final String input;
        private int pos;

        JsonParser(String input) {
            this.input = input;
            this.pos = 0;
        }

        boolean isAtEnd() {
            return pos >= input.length();
        }

        void skipWhitespace() {
            while (pos < input.length()) {
                char c = input.charAt(pos);
                if (c == ' ' || c == '\t' || c == '\r' || c == '\n') {
                    pos++;
                } else {
                    break;
                }
            }
        }

        Map<String, ParsedValue> parseRootObject() {
            skipWhitespace();
            expect('{');
            Map<String, ParsedValue> result = new LinkedHashMap<>();
            skipWhitespace();
            if (peek('}')) {
                pos++;
                skipWhitespace();
                if (!isAtEnd()) {
                    throw new IllegalArgumentException("Unexpected trailing characters after JSON object at pos " + pos);
                }
                return result;
            }
            while (true) {
                skipWhitespace();
                String key = parseString();
                skipWhitespace();
                expect(':');
                skipWhitespace();
                ParsedValue value = parseValue();
                result.put(key, value);
                skipWhitespace();
                if (peek(',')) {
                    pos++;
                } else if (peek('}')) {
                    pos++;
                    break;
                } else {
                    throw new IllegalArgumentException("Expected ',' or '}' in JSON object at pos " + pos);
                }
            }
            skipWhitespace();
            if (!isAtEnd()) {
                throw new IllegalArgumentException("Unexpected trailing characters after JSON object at pos " + pos);
            }
            return result;
        }

        ParsedValue parseValue() {
            skipWhitespace();
            if (isAtEnd()) {
                throw new IllegalArgumentException("Unexpected end of JSON input");
            }
            char c = input.charAt(pos);
            int start = pos;
            if (c == '"') {
                String decoded = parseString();
                return ParsedValue.ofString(decoded, input.substring(start, pos));
            } else if (c == '{') {
                skipObject();
                return ParsedValue.ofRaw(input.substring(start, pos));
            } else if (c == '[') {
                skipArray();
                return ParsedValue.ofRaw(input.substring(start, pos));
            } else if (c == 't' && input.startsWith("true", pos)) {
                pos += 4;
                return ParsedValue.ofRaw("true");
            } else if (c == 'f' && input.startsWith("false", pos)) {
                pos += 5;
                return ParsedValue.ofRaw("false");
            } else if (c == 'n' && input.startsWith("null", pos)) {
                pos += 4;
                return ParsedValue.ofNull();
            } else if (c == '-' || (c >= '0' && c <= '9')) {
                skipNumber();
                return ParsedValue.ofRaw(input.substring(start, pos));
            }
            throw new IllegalArgumentException("Unexpected character '" + c + "' at pos " + pos);
        }

        private void skipObject() {
            expect('{');
            skipWhitespace();
            if (peek('}')) {
                pos++;
                return;
            }
            while (true) {
                skipWhitespace();
                parseString();
                skipWhitespace();
                expect(':');
                skipWhitespace();
                parseValue();
                skipWhitespace();
                if (peek(',')) {
                    pos++;
                } else if (peek('}')) {
                    pos++;
                    return;
                } else {
                    throw new IllegalArgumentException("Expected ',' or '}' in nested JSON object at pos " + pos);
                }
            }
        }

        private void skipArray() {
            expect('[');
            skipWhitespace();
            if (peek(']')) {
                pos++;
                return;
            }
            while (true) {
                skipWhitespace();
                parseValue();
                skipWhitespace();
                if (peek(',')) {
                    pos++;
                } else if (peek(']')) {
                    pos++;
                    return;
                } else {
                    throw new IllegalArgumentException("Expected ',' or ']' in JSON array at pos " + pos);
                }
            }
        }

        private void skipNumber() {
            if (peek('-')) {
                pos++;
            }
            if (isAtEnd() || !Character.isDigit(input.charAt(pos))) {
                throw new IllegalArgumentException("Invalid JSON number at pos " + pos);
            }
            if (input.charAt(pos) == '0') {
                pos++;
            } else {
                while (!isAtEnd() && Character.isDigit(input.charAt(pos))) {
                    pos++;
                }
            }
            if (peek('.')) {
                pos++;
                if (isAtEnd() || !Character.isDigit(input.charAt(pos))) {
                    throw new IllegalArgumentException("Invalid JSON fraction at pos " + pos);
                }
                while (!isAtEnd() && Character.isDigit(input.charAt(pos))) {
                    pos++;
                }
            }
            if (peek('e') || peek('E')) {
                pos++;
                if (peek('+') || peek('-')) {
                    pos++;
                }
                if (isAtEnd() || !Character.isDigit(input.charAt(pos))) {
                    throw new IllegalArgumentException("Invalid JSON exponent at pos " + pos);
                }
                while (!isAtEnd() && Character.isDigit(input.charAt(pos))) {
                    pos++;
                }
            }
        }

        private String parseString() {
            expect('"');
            StringBuilder sb = new StringBuilder();
            while (!isAtEnd()) {
                char c = input.charAt(pos++);
                if (c == '"') {
                    return sb.toString();
                }
                if (c == '\\') {
                    if (isAtEnd()) {
                        throw new IllegalArgumentException("Unterminated escape sequence in JSON string");
                    }
                    char esc = input.charAt(pos++);
                    switch (esc) {
                        case '"' -> sb.append('"');
                        case '\\' -> sb.append('\\');
                        case '/' -> sb.append('/');
                        case 'b' -> sb.append('\b');
                        case 'f' -> sb.append('\f');
                        case 'n' -> sb.append('\n');
                        case 'r' -> sb.append('\r');
                        case 't' -> sb.append('\t');
                        case 'u' -> {
                            if (pos + 4 > input.length()) {
                                throw new IllegalArgumentException("Invalid unicode escape in JSON string");
                            }
                            String hex = input.substring(pos, pos + 4);
                            try {
                                sb.append((char) Integer.parseInt(hex, 16));
                            } catch (NumberFormatException e) {
                                throw new IllegalArgumentException("Invalid unicode escape '\\u" + hex + "'", e);
                            }
                            pos += 4;
                        }
                        default -> throw new IllegalArgumentException("Invalid escape '\\" + esc + "' in JSON string");
                    }
                } else if (c < 0x20) {
                    throw new IllegalArgumentException("Unescaped control character in JSON string at pos " + (pos - 1));
                } else {
                    sb.append(c);
                }
            }
            throw new IllegalArgumentException("Unterminated JSON string");
        }

        private boolean peek(char expected) {
            return !isAtEnd() && input.charAt(pos) == expected;
        }

        private void expect(char expected) {
            if (isAtEnd() || input.charAt(pos) != expected) {
                throw new IllegalArgumentException("Expected '" + expected + "' at pos " + pos);
            }
            pos++;
        }
    }
}
