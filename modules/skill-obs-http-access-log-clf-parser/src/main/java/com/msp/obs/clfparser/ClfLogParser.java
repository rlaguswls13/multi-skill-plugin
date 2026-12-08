package com.msp.obs.clfparser;

import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

/**
 * High-speed, zero-backtrack Apache/Nginx Common Log Format (CLF) &amp; Combined Log Format parser.
 * <p>
 * CLF format:
 * {@code <clientIp> <ident> <authUser> [<timestamp>] "<method> <path> <protocol>" <status> <bytes>}
 * <p>
 * Combined format appends:
 * {@code "<referer>" "<userAgent>"}
 */
public final class ClfLogParser {

    private static final DateTimeFormatter CLF_TIMESTAMP_FORMAT =
            DateTimeFormatter.ofPattern("dd/MMM/yyyy:HH:mm:ss Z", Locale.ENGLISH);

    private ClfLogParser() {
    }

    /**
     * Parses a single CLF or Combined log line.
     *
     * @throws IllegalArgumentException if the line is null, blank, or malformed
     */
    public static AccessLogEntry parse(String line) {
        if (line == null || line.isBlank()) {
            throw new IllegalArgumentException("Log line must not be null or blank");
        }
        Scanner scanner = new Scanner(line.trim());

        String clientIp = scanner.readToken("clientIp");
        String ident = normalizeDash(scanner.readToken("ident"));
        String authUser = normalizeDash(scanner.readToken("authUser"));

        String rawTimestamp = scanner.readBracketed("timestamp");
        OffsetDateTime timestamp = parseTimestamp(rawTimestamp);

        String requestLine = scanner.readQuoted("request");
        String method = null;
        String path = null;
        String protocol = null;
        if (!requestLine.isEmpty() && !"-".equals(requestLine)) {
            String[] reqParts = requestLine.split(" ");
            if (reqParts.length >= 3) {
                method = reqParts[0];
                protocol = reqParts[reqParts.length - 1];
                if (reqParts.length == 3) {
                    path = reqParts[1];
                } else {
                    // Handle paths containing spaces
                    StringBuilder pathBuilder = new StringBuilder();
                    for (int i = 1; i < reqParts.length - 1; i++) {
                        if (i > 1) {
                            pathBuilder.append(' ');
                        }
                        pathBuilder.append(reqParts[i]);
                    }
                    path = pathBuilder.toString();
                }
            } else if (reqParts.length == 2) {
                method = reqParts[0];
                path = reqParts[1];
            } else {
                path = reqParts[0];
            }
        }

        String statusToken = scanner.readToken("statusCode");
        int statusCode = parseStatusCode(statusToken);

        String bytesToken = scanner.readToken("bytesSent");
        long bytesSent = parseBytesSent(bytesToken);

        scanner.skipSpaces();
        if (!scanner.hasMore()) {
            return new AccessLogEntry(
                    clientIp, ident, authUser, timestamp, rawTimestamp,
                    method, path, protocol, statusCode, bytesSent,
                    null, null, LogFormat.COMMON
            );
        }

        String referer = normalizeDash(scanner.readQuoted("referer"));
        String userAgent = normalizeDash(scanner.readQuoted("userAgent"));
        scanner.skipSpaces();
        if (scanner.hasMore()) {
            throw new IllegalArgumentException("Unexpected trailing characters at position " + scanner.pos);
        }

        return new AccessLogEntry(
                clientIp, ident, authUser, timestamp, rawTimestamp,
                method, path, protocol, statusCode, bytesSent,
                referer, userAgent, LogFormat.COMBINED
        );
    }

    /**
     * Attempts to parse a log line, returning {@link Optional#empty()} if malformed.
     */
    public static Optional<AccessLogEntry> tryParse(String line) {
        if (line == null || line.isBlank()) {
            return Optional.empty();
        }
        try {
            return Optional.of(parse(line));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    /**
     * Parses a list of log lines, skipping null or blank lines.
     */
    public static List<AccessLogEntry> parseAll(List<String> lines) {
        Objects.requireNonNull(lines, "lines must not be null");
        List<AccessLogEntry> result = new ArrayList<>(lines.size());
        for (String line : lines) {
            if (line != null && !line.isBlank()) {
                result.add(parse(line));
            }
        }
        return List.copyOf(result);
    }

    private static String normalizeDash(String value) {
        return (value == null || value.isEmpty() || "-".equals(value)) ? null : value;
    }

    private static OffsetDateTime parseTimestamp(String raw) {
        try {
            return OffsetDateTime.parse(raw, CLF_TIMESTAMP_FORMAT);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Invalid CLF timestamp: " + raw, e);
        }
    }

    private static int parseStatusCode(String token) {
        try {
            int code = Integer.parseInt(token);
            if (code < 100 || code > 599) {
                throw new IllegalArgumentException("HTTP status code out of range [100..599]: " + code);
            }
            return code;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Invalid HTTP status code: " + token, e);
        }
    }

    private static long parseBytesSent(String token) {
        if ("-".equals(token)) {
            return 0L;
        }
        try {
            long bytes = Long.parseLong(token);
            if (bytes < 0) {
                throw new IllegalArgumentException("bytesSent must be >= 0: " + bytes);
            }
            return bytes;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Invalid bytesSent value: " + token, e);
        }
    }

    private static final class Scanner {
        private final String input;
        private final int length;
        private int pos;

        Scanner(String input) {
            this.input = input;
            this.length = input.length();
        }

        boolean hasMore() {
            return pos < length;
        }

        void skipSpaces() {
            while (pos < length && input.charAt(pos) == ' ') {
                pos++;
            }
        }

        String readToken(String fieldName) {
            skipSpaces();
            if (pos >= length) {
                throw new IllegalArgumentException("Missing field: " + fieldName);
            }
            int start = pos;
            while (pos < length && input.charAt(pos) != ' ') {
                pos++;
            }
            return input.substring(start, pos);
        }

        String readBracketed(String fieldName) {
            skipSpaces();
            if (pos >= length || input.charAt(pos) != '[') {
                throw new IllegalArgumentException("Expected '[' for field: " + fieldName);
            }
            pos++; // skip '['
            int start = pos;
            int end = input.indexOf(']', start);
            if (end < 0) {
                throw new IllegalArgumentException("Unterminated '[' for field: " + fieldName);
            }
            pos = end + 1;
            return input.substring(start, end);
        }

        String readQuoted(String fieldName) {
            skipSpaces();
            if (pos >= length || input.charAt(pos) != '"') {
                throw new IllegalArgumentException("Expected '\"' for field: " + fieldName);
            }
            pos++; // skip opening '"'
            StringBuilder sb = new StringBuilder();
            while (pos < length) {
                char c = input.charAt(pos++);
                if (c == '\\' && pos < length) {
                    char next = input.charAt(pos++);
                    if (next == '"' || next == '\\') {
                        sb.append(next);
                    } else {
                        sb.append('\\').append(next);
                    }
                } else if (c == '"') {
                    return sb.toString();
                } else {
                    sb.append(c);
                }
            }
            throw new IllegalArgumentException("Unterminated '\"' for field: " + fieldName);
        }
    }
}
