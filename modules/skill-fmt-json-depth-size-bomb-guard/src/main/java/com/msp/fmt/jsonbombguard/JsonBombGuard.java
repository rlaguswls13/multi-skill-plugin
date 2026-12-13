package com.msp.fmt.jsonbombguard;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Configurable JSON bomb defense parser enforcing {@code maxDepth}, {@code maxTotalKeys},
 * {@code maxStringLength}, {@code maxArrayLength}, and {@code maxInputBytes} limits before and
 * during parsing.
 *
 * <p>Depth and string-length checks abort immediately before recursing or growing buffers,
 * preventing {@link StackOverflowError} and {@link OutOfMemoryError} from adversarial payloads.
 */
public final class JsonBombGuard {

    private JsonBombGuard() {
    }

    public static GuardReport inspect(String json, BombGuardPolicy policy) {
        Objects.requireNonNull(json, "json must not be null");
        Objects.requireNonNull(policy, "policy must not be null");
        long byteLen = computeUtf8ByteLength(json);
        if (byteLen > policy.maxInputBytes()) {
            return byteLimitReport(byteLen, policy.maxInputBytes());
        }
        GuardedParser parser = new GuardedParser(json, byteLen, policy, false);
        return parser.runInspection();
    }

    public static GuardReport inspect(byte[] utf8Bytes, BombGuardPolicy policy) {
        Objects.requireNonNull(utf8Bytes, "utf8Bytes must not be null");
        Objects.requireNonNull(policy, "policy must not be null");
        if (utf8Bytes.length > policy.maxInputBytes()) {
            return byteLimitReport(utf8Bytes.length, policy.maxInputBytes());
        }
        String json = new String(utf8Bytes, StandardCharsets.UTF_8);
        GuardedParser parser = new GuardedParser(json, utf8Bytes.length, policy, false);
        return parser.runInspection();
    }

    public static Object guardAndParse(String json, BombGuardPolicy policy) {
        Objects.requireNonNull(json, "json must not be null");
        Objects.requireNonNull(policy, "policy must not be null");
        long byteLen = computeUtf8ByteLength(json);
        if (byteLen > policy.maxInputBytes()) {
            throw new JsonBombViolationException(byteLimitReport(byteLen, policy.maxInputBytes()));
        }
        GuardedParser parser = new GuardedParser(json, byteLen, policy, true);
        return parser.runParse();
    }

    public static Object guardAndParse(byte[] utf8Bytes, BombGuardPolicy policy) {
        Objects.requireNonNull(utf8Bytes, "utf8Bytes must not be null");
        Objects.requireNonNull(policy, "policy must not be null");
        if (utf8Bytes.length > policy.maxInputBytes()) {
            throw new JsonBombViolationException(byteLimitReport(utf8Bytes.length, policy.maxInputBytes()));
        }
        String json = new String(utf8Bytes, StandardCharsets.UTF_8);
        GuardedParser parser = new GuardedParser(json, utf8Bytes.length, policy, true);
        return parser.runParse();
    }

    private static GuardReport byteLimitReport(long observed, long limit) {
        GuardViolation v = new GuardViolation(
                ViolationType.MAX_INPUT_BYTES_EXCEEDED,
                "Input size " + observed + " bytes exceeds limit of " + limit + " bytes",
                observed,
                limit,
                1,
                1
        );
        return new GuardReport(false, observed, 0, 0, 0, 0, List.of(v));
    }

    private static long computeUtf8ByteLength(String s) {
        long bytes = 0;
        int len = s.length();
        for (int i = 0; i < len; i++) {
            char c = s.charAt(i);
            if (c < 0x80) {
                bytes += 1;
            } else if (c < 0x800) {
                bytes += 2;
            } else if (Character.isHighSurrogate(c) && i + 1 < len && Character.isLowSurrogate(s.charAt(i + 1))) {
                bytes += 4;
                i++;
            } else {
                bytes += 3;
            }
        }
        return bytes;
    }

    private static final class AbortSignal extends RuntimeException {
        AbortSignal() {
            super(null, null, false, false);
        }
    }

    private static final class GuardedParser {
        private final String input;
        private final int length;
        private final long inputBytes;
        private final BombGuardPolicy policy;
        private final boolean buildDom;

        private int pos = 0;
        private int line = 1;
        private int col = 1;

        private int maxObservedDepth = 0;
        private int totalKeys = 0;
        private int maxObservedStringLength = 0;
        private int maxObservedArrayLength = 0;
        private final List<GuardViolation> violations = new ArrayList<>();

        GuardedParser(String input, long inputBytes, BombGuardPolicy policy, boolean buildDom) {
            this.input = input;
            this.length = input.length();
            this.inputBytes = inputBytes;
            this.policy = policy;
            this.buildDom = buildDom;
        }

        GuardReport runInspection() {
            try {
                skipWhitespace();
                if (pos >= length) {
                    fail(ViolationType.MALFORMED_JSON, "Empty JSON input", 0, 0);
                }
                parseValue(0);
                skipWhitespace();
                if (pos < length) {
                    fail(ViolationType.MALFORMED_JSON,
                            "Unexpected trailing character '" + input.charAt(pos) + "'", 0, 0);
                }
            } catch (AbortSignal ignored) {
                // Violation recorded in violations list
            }
            return buildReport();
        }

        Object runParse() {
            Object result = null;
            try {
                skipWhitespace();
                if (pos >= length) {
                    fail(ViolationType.MALFORMED_JSON, "Empty JSON input", 0, 0);
                }
                result = parseValue(0);
                skipWhitespace();
                if (pos < length) {
                    fail(ViolationType.MALFORMED_JSON,
                            "Unexpected trailing character '" + input.charAt(pos) + "'", 0, 0);
                }
            } catch (AbortSignal ignored) {
                throw new JsonBombViolationException(buildReport());
            }
            if (!violations.isEmpty()) {
                throw new JsonBombViolationException(buildReport());
            }
            return result;
        }

        private GuardReport buildReport() {
            return new GuardReport(
                    violations.isEmpty(),
                    inputBytes,
                    maxObservedDepth,
                    totalKeys,
                    maxObservedStringLength,
                    maxObservedArrayLength,
                    violations
            );
        }

        private Object parseValue(int depth) {
            skipWhitespace();
            if (pos >= length) {
                fail(ViolationType.MALFORMED_JSON, "Unexpected end of JSON input", 0, 0);
            }
            char c = input.charAt(pos);
            return switch (c) {
                case '{' -> parseObject(depth + 1);
                case '[' -> parseArray(depth + 1);
                case '"' -> parseString();
                case 't' -> expectLiteral("true", Boolean.TRUE);
                case 'f' -> expectLiteral("false", Boolean.FALSE);
                case 'n' -> expectLiteral("null", null);
                default -> {
                    if (c == '-' || (c >= '0' && c <= '9')) {
                        yield parseNumber();
                    }
                    fail(ViolationType.MALFORMED_JSON, "Unexpected character '" + c + "'", 0, 0);
                    yield null;
                }
            };
        }

        private Map<String, Object> parseObject(int nextDepth) {
            if (nextDepth > maxObservedDepth) {
                maxObservedDepth = nextDepth;
            }
            if (nextDepth > policy.maxDepth()) {
                fail(ViolationType.MAX_DEPTH_EXCEEDED,
                        "Nesting depth " + nextDepth + " exceeds limit of " + policy.maxDepth(),
                        nextDepth, policy.maxDepth());
            }

            advance(); // '{'
            Map<String, Object> map = buildDom ? new LinkedHashMap<>() : null;
            skipWhitespace();
            if (pos < length && input.charAt(pos) == '}') {
                advance();
                return map;
            }

            while (true) {
                skipWhitespace();
                if (pos >= length || input.charAt(pos) != '"') {
                    fail(ViolationType.MALFORMED_JSON, "Expected object key string", 0, 0);
                }
                totalKeys++;
                if (totalKeys > policy.maxTotalKeys()) {
                    fail(ViolationType.MAX_TOTAL_KEYS_EXCEEDED,
                            "Total keys " + totalKeys + " exceeds limit of " + policy.maxTotalKeys(),
                            totalKeys, policy.maxTotalKeys());
                }
                String key = parseString();

                skipWhitespace();
                if (pos >= length || input.charAt(pos) != ':') {
                    fail(ViolationType.MALFORMED_JSON, "Expected ':' after object key", 0, 0);
                }
                advance(); // ':'

                Object val = parseValue(nextDepth);
                if (buildDom) {
                    map.put(key, val);
                }

                skipWhitespace();
                if (pos >= length) {
                    fail(ViolationType.MALFORMED_JSON, "Unterminated JSON object", 0, 0);
                }
                char next = input.charAt(pos);
                if (next == ',') {
                    advance();
                } else if (next == '}') {
                    advance();
                    return map;
                } else {
                    fail(ViolationType.MALFORMED_JSON,
                            "Expected ',' or '}' in object, found '" + next + "'", 0, 0);
                }
            }
        }

        private List<Object> parseArray(int nextDepth) {
            if (nextDepth > maxObservedDepth) {
                maxObservedDepth = nextDepth;
            }
            if (nextDepth > policy.maxDepth()) {
                fail(ViolationType.MAX_DEPTH_EXCEEDED,
                        "Nesting depth " + nextDepth + " exceeds limit of " + policy.maxDepth(),
                        nextDepth, policy.maxDepth());
            }

            advance(); // '['
            List<Object> list = buildDom ? new ArrayList<>() : null;
            skipWhitespace();
            if (pos < length && input.charAt(pos) == ']') {
                advance();
                return list;
            }

            int count = 0;
            while (true) {
                count++;
                if (count > maxObservedArrayLength) {
                    maxObservedArrayLength = count;
                }
                if (count > policy.maxArrayLength()) {
                    fail(ViolationType.MAX_ARRAY_LENGTH_EXCEEDED,
                            "Array length " + count + " exceeds limit of " + policy.maxArrayLength(),
                            count, policy.maxArrayLength());
                }

                Object item = parseValue(nextDepth);
                if (buildDom) {
                    list.add(item);
                }

                skipWhitespace();
                if (pos >= length) {
                    fail(ViolationType.MALFORMED_JSON, "Unterminated JSON array", 0, 0);
                }
                char next = input.charAt(pos);
                if (next == ',') {
                    advance();
                } else if (next == ']') {
                    advance();
                    return list;
                } else {
                    fail(ViolationType.MALFORMED_JSON,
                            "Expected ',' or ']' in array, found '" + next + "'", 0, 0);
                }
            }
        }

        private String parseString() {
            advance(); // '"'
            StringBuilder sb = buildDom ? new StringBuilder() : null;
            int charCount = 0;

            while (pos < length) {
                char c = advance();
                if (c == '"') {
                    return buildDom ? sb.toString() : null;
                }
                char decoded;
                if (c == '\\') {
                    if (pos >= length) {
                        fail(ViolationType.MALFORMED_JSON, "Unterminated escape sequence", 0, 0);
                    }
                    char esc = advance();
                    decoded = switch (esc) {
                        case '"', '\\', '/' -> esc;
                        case 'b' -> '\b';
                        case 'f' -> '\f';
                        case 'n' -> '\n';
                        case 'r' -> '\r';
                        case 't' -> '\t';
                        case 'u' -> {
                            if (pos + 4 > length) {
                                fail(ViolationType.MALFORMED_JSON, "Incomplete unicode escape", 0, 0);
                            }
                            int codeUnit = 0;
                            for (int i = 0; i < 4; i++) {
                                char h = advance();
                                int digit = Character.digit(h, 16);
                                if (digit < 0) {
                                    fail(ViolationType.MALFORMED_JSON, "Invalid hex digit in unicode escape", 0, 0);
                                }
                                codeUnit = (codeUnit << 4) | digit;
                            }
                            yield (char) codeUnit;
                        }
                        default -> {
                            fail(ViolationType.MALFORMED_JSON, "Invalid escape sequence '\\" + esc + "'", 0, 0);
                            yield 0;
                        }
                    };
                } else if (c < 0x20) {
                    fail(ViolationType.MALFORMED_JSON, "Unescaped control character in string", 0, 0);
                    return null;
                } else {
                    decoded = c;
                }

                charCount++;
                if (charCount > maxObservedStringLength) {
                    maxObservedStringLength = charCount;
                }
                if (charCount > policy.maxStringLength()) {
                    fail(ViolationType.MAX_STRING_LENGTH_EXCEEDED,
                            "String length " + charCount + " exceeds limit of " + policy.maxStringLength(),
                            charCount, policy.maxStringLength());
                }
                if (buildDom) {
                    sb.append(decoded);
                }
            }
            fail(ViolationType.MALFORMED_JSON, "Unterminated string literal", 0, 0);
            return null;
        }

        private Object parseNumber() {
            int start = pos;
            if (pos < length && input.charAt(pos) == '-') {
                advance();
            }
            if (pos >= length) {
                fail(ViolationType.MALFORMED_JSON, "Invalid number", 0, 0);
            }
            char c = input.charAt(pos);
            if (c == '0') {
                advance();
            } else if (c >= '1' && c <= '9') {
                while (pos < length && Character.isDigit(input.charAt(pos))) {
                    advance();
                }
            } else {
                fail(ViolationType.MALFORMED_JSON, "Invalid number syntax", 0, 0);
            }
            boolean isFloat = false;
            if (pos < length && input.charAt(pos) == '.') {
                isFloat = true;
                advance();
                if (pos >= length || !Character.isDigit(input.charAt(pos))) {
                    fail(ViolationType.MALFORMED_JSON, "Invalid fractional number", 0, 0);
                }
                while (pos < length && Character.isDigit(input.charAt(pos))) {
                    advance();
                }
            }
            if (pos < length && (input.charAt(pos) == 'e' || input.charAt(pos) == 'E')) {
                isFloat = true;
                advance();
                if (pos < length && (input.charAt(pos) == '+' || input.charAt(pos) == '-')) {
                    advance();
                }
                if (pos >= length || !Character.isDigit(input.charAt(pos))) {
                    fail(ViolationType.MALFORMED_JSON, "Invalid exponent in number", 0, 0);
                }
                while (pos < length && Character.isDigit(input.charAt(pos))) {
                    advance();
                }
            }
            if (!buildDom) {
                return null;
            }
            String numStr = input.substring(start, pos);
            try {
                if (isFloat) {
                    return Double.parseDouble(numStr);
                }
                return Long.parseLong(numStr);
            } catch (NumberFormatException e) {
                return Double.parseDouble(numStr);
            }
        }

        private Object expectLiteral(String literal, Object value) {
            for (int i = 0; i < literal.length(); i++) {
                if (pos >= length || input.charAt(pos) != literal.charAt(i)) {
                    fail(ViolationType.MALFORMED_JSON, "Expected literal '" + literal + "'", 0, 0);
                }
                advance();
            }
            return value;
        }

        private void skipWhitespace() {
            while (pos < length) {
                char c = input.charAt(pos);
                if (c == ' ' || c == '\t' || c == '\n' || c == '\r') {
                    advance();
                } else {
                    break;
                }
            }
        }

        private char advance() {
            char c = input.charAt(pos++);
            if (c == '\n') {
                line++;
                col = 1;
            } else if (c == '\r') {
                if (pos < length && input.charAt(pos) == '\n') {
                    pos++;
                }
                line++;
                col = 1;
            } else {
                col++;
            }
            return c;
        }

        private void fail(ViolationType type, String message, long observed, long limit) {
            violations.add(new GuardViolation(type, message, observed, limit, line, col));
            throw new AbortSignal();
        }
    }
}
