package com.msp.fmt.jsonsax;

import java.io.IOException;
import java.io.Reader;
import java.io.StringReader;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;

/**
 * Event-driven O(1)-memory streaming JSON pull &amp; SAX tokenizer over {@link Reader} in pure Java 21.
 *
 * <p>Uses a fixed-size character buffer and a compact primitive state stack without ever building
 * an in-memory DOM tree. Enforces strict RFC 8259 JSON syntax.
 */
public final class JsonPullParser implements AutoCloseable {

    private static final int BUFFER_SIZE = 8192;
    private static final int DEFAULT_MAX_DEPTH = 512;

    private static final byte STATE_OBJ_START = 1;
    private static final byte STATE_OBJ_AFTER_KEY = 2;
    private static final byte STATE_OBJ_NEXT = 3;
    private static final byte STATE_ARR_START = 4;
    private static final byte STATE_ARR_NEXT = 5;

    private final Reader reader;
    private final char[] buffer = new char[BUFFER_SIZE];
    private int bufPos;
    private int bufLimit;
    private boolean eof;

    private long line = 1;
    private long col = 1;

    private final byte[] stateStack;
    private int depth;
    private boolean rootStarted;
    private boolean rootFinished;

    private JsonEvent peekedEvent;

    public JsonPullParser(Reader reader) {
        this(reader, DEFAULT_MAX_DEPTH);
    }

    public JsonPullParser(Reader reader, int maxDepth) {
        this.reader = Objects.requireNonNull(reader, "reader must not be null");
        if (maxDepth < 1) {
            throw new IllegalArgumentException("maxDepth must be >= 1");
        }
        this.stateStack = new byte[maxDepth];
    }

    /**
     * Streams all JSON events from {@code reader} into {@code handler} with O(1) memory overhead.
     */
    public static void parse(Reader reader, JsonSaxHandler handler) throws IOException {
        Objects.requireNonNull(handler, "handler must not be null");
        try (JsonPullParser parser = new JsonPullParser(reader)) {
            while (parser.hasNext()) {
                JsonEvent event = parser.next();
                handler.onEvent(event);
                switch (event.type()) {
                    case START_OBJECT -> handler.onStartObject();
                    case END_OBJECT -> handler.onEndObject();
                    case START_ARRAY -> handler.onStartArray();
                    case END_ARRAY -> handler.onEndArray();
                    case KEY -> handler.onKey(event.text());
                    case STRING -> handler.onString(event.text());
                    case NUMBER -> handler.onNumber(event.text());
                    case BOOLEAN -> handler.onBoolean(event.asBoolean());
                    case NULL -> handler.onNull();
                }
            }
        }
    }

    /**
     * Convenience push-style SAX parser for an in-memory JSON string.
     */
    public static void parse(String json, JsonSaxHandler handler) {
        Objects.requireNonNull(json, "json must not be null");
        try {
            parse(new StringReader(json), handler);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /**
     * Reads all events into a {@link List}. Intended for small documents or testing.
     */
    public static List<JsonEvent> readAll(Reader reader) throws IOException {
        List<JsonEvent> events = new ArrayList<>();
        try (JsonPullParser parser = new JsonPullParser(reader)) {
            while (parser.hasNext()) {
                events.add(parser.next());
            }
        }
        return events;
    }

    public boolean hasNext() throws IOException {
        if (peekedEvent != null) {
            return true;
        }
        if (rootFinished) {
            return false;
        }
        peekedEvent = readNextEvent();
        return peekedEvent != null;
    }

    public JsonEvent next() throws IOException {
        if (!hasNext()) {
            throw new NoSuchElementException("No more JSON events");
        }
        JsonEvent event = peekedEvent;
        peekedEvent = null;
        return event;
    }

    @Override
    public void close() throws IOException {
        reader.close();
    }

    private JsonEvent readNextEvent() throws IOException {
        skipWhitespace();

        if (!rootStarted) {
            int ch = peekChar();
            if (ch == -1) {
                throw error("Empty JSON input");
            }
            rootStarted = true;
            JsonEvent event = readValueEvent();
            if (depth == 0) {
                finishRoot();
            }
            return event;
        }

        if (depth == 0) {
            finishRoot();
            return null;
        }

        byte state = stateStack[depth - 1];
        switch (state) {
            case STATE_OBJ_START -> {
                int ch = peekChar();
                if (ch == '}') {
                    long l = line, c = col;
                    nextChar();
                    popState();
                    onValueCompleted();
                    return new JsonEvent(JsonEventType.END_OBJECT, "}", l, c);
                }
                if (ch == '"') {
                    long l = line, c = col;
                    String key = readStringLiteral();
                    stateStack[depth - 1] = STATE_OBJ_AFTER_KEY;
                    return new JsonEvent(JsonEventType.KEY, key, l, c);
                }
                throw error("Expected object key '\"' or '}'");
            }
            case STATE_OBJ_AFTER_KEY -> {
                int ch = peekChar();
                if (ch != ':') {
                    throw error("Expected ':' after object key");
                }
                nextChar();
                skipWhitespace();
                stateStack[depth - 1] = STATE_OBJ_NEXT;
                return readValueEvent();
            }
            case STATE_OBJ_NEXT -> {
                int ch = peekChar();
                if (ch == '}') {
                    long l = line, c = col;
                    nextChar();
                    popState();
                    onValueCompleted();
                    return new JsonEvent(JsonEventType.END_OBJECT, "}", l, c);
                }
                if (ch == ',') {
                    nextChar();
                    skipWhitespace();
                    if (peekChar() != '"') {
                        throw error("Expected object key '\"' after ','");
                    }
                    long l = line, c = col;
                    String key = readStringLiteral();
                    stateStack[depth - 1] = STATE_OBJ_AFTER_KEY;
                    return new JsonEvent(JsonEventType.KEY, key, l, c);
                }
                throw error("Expected ',' or '}' in object");
            }
            case STATE_ARR_START -> {
                int ch = peekChar();
                if (ch == ']') {
                    long l = line, c = col;
                    nextChar();
                    popState();
                    onValueCompleted();
                    return new JsonEvent(JsonEventType.END_ARRAY, "]", l, c);
                }
                stateStack[depth - 1] = STATE_ARR_NEXT;
                return readValueEvent();
            }
            case STATE_ARR_NEXT -> {
                int ch = peekChar();
                if (ch == ']') {
                    long l = line, c = col;
                    nextChar();
                    popState();
                    onValueCompleted();
                    return new JsonEvent(JsonEventType.END_ARRAY, "]", l, c);
                }
                if (ch == ',') {
                    nextChar();
                    skipWhitespace();
                    return readValueEvent();
                }
                throw error("Expected ',' or ']' in array");
            }
            default -> throw error("Invalid parser state");
        }
    }

    private JsonEvent readValueEvent() throws IOException {
        int ch = peekChar();
        if (ch == -1) {
            throw error("Unexpected end of input while expecting a JSON value");
        }
        long startLine = line;
        long startCol = col;
        return switch (ch) {
            case '{' -> {
                nextChar();
                pushState(STATE_OBJ_START);
                yield new JsonEvent(JsonEventType.START_OBJECT, "{", startLine, startCol);
            }
            case '[' -> {
                nextChar();
                pushState(STATE_ARR_START);
                yield new JsonEvent(JsonEventType.START_ARRAY, "[", startLine, startCol);
            }
            case '"' -> new JsonEvent(JsonEventType.STRING, readStringLiteral(), startLine, startCol);
            case 't' -> {
                expectLiteral("true");
                yield new JsonEvent(JsonEventType.BOOLEAN, "true", startLine, startCol);
            }
            case 'f' -> {
                expectLiteral("false");
                yield new JsonEvent(JsonEventType.BOOLEAN, "false", startLine, startCol);
            }
            case 'n' -> {
                expectLiteral("null");
                yield new JsonEvent(JsonEventType.NULL, "null", startLine, startCol);
            }
            case '-', '0', '1', '2', '3', '4', '5', '6', '7', '8', '9' ->
                    new JsonEvent(JsonEventType.NUMBER, readNumberLiteral(), startLine, startCol);
            default -> throw error("Unexpected character '" + (char) ch + "'");
        };
    }

    private void onValueCompleted() throws IOException {
        if (depth == 0) {
            finishRoot();
        }
    }

    private void finishRoot() throws IOException {
        skipWhitespace();
        int ch = peekChar();
        if (ch != -1) {
            throw error("Unexpected trailing character '" + (char) ch + "'");
        }
        rootFinished = true;
    }

    private String readStringLiteral() throws IOException {
        nextChar(); // opening '"'
        StringBuilder sb = new StringBuilder();
        while (true) {
            int ch = nextChar();
            if (ch == -1) {
                throw error("Unterminated string literal");
            }
            if (ch == '"') {
                return sb.toString();
            }
            if (ch < 0x20) {
                throw error("Unescaped control character in string: 0x" + Integer.toHexString(ch));
            }
            if (ch == '\\') {
                int esc = nextChar();
                if (esc == -1) {
                    throw error("Unterminated escape sequence");
                }
                switch (esc) {
                    case '"', '\\', '/' -> sb.append((char) esc);
                    case 'b' -> sb.append('\b');
                    case 'f' -> sb.append('\f');
                    case 'n' -> sb.append('\n');
                    case 'r' -> sb.append('\r');
                    case 't' -> sb.append('\t');
                    case 'u' -> sb.append((char) readHex4());
                    default -> throw error("Invalid escape sequence '\\" + (char) esc + "'");
                }
            } else {
                sb.append((char) ch);
            }
        }
    }

    private int readHex4() throws IOException {
        int val = 0;
        for (int i = 0; i < 4; i++) {
            int ch = nextChar();
            if (ch == -1) {
                throw error("Unexpected end of input in \\uXXXX escape");
            }
            int digit = Character.digit(ch, 16);
            if (digit < 0) {
                throw error("Invalid hex digit '" + (char) ch + "' in \\uXXXX escape");
            }
            val = (val << 4) | digit;
        }
        return val;
    }

    private String readNumberLiteral() throws IOException {
        StringBuilder sb = new StringBuilder();
        if (peekChar() == '-') {
            sb.append((char) nextChar());
        }
        int first = peekChar();
        if (first == '0') {
            sb.append((char) nextChar());
            int afterZero = peekChar();
            if (afterZero >= '0' && afterZero <= '9') {
                throw error("Leading zeros are not allowed in JSON numbers");
            }
        } else if (first >= '1' && first <= '9') {
            while (isDigit(peekChar())) {
                sb.append((char) nextChar());
            }
        } else {
            throw error("Invalid number literal");
        }

        if (peekChar() == '.') {
            sb.append((char) nextChar());
            if (!isDigit(peekChar())) {
                throw error("Expected digit after decimal point");
            }
            while (isDigit(peekChar())) {
                sb.append((char) nextChar());
            }
        }

        int exp = peekChar();
        if (exp == 'e' || exp == 'E') {
            sb.append((char) nextChar());
            int sign = peekChar();
            if (sign == '+' || sign == '-') {
                sb.append((char) nextChar());
            }
            if (!isDigit(peekChar())) {
                throw error("Expected digit in exponent");
            }
            while (isDigit(peekChar())) {
                sb.append((char) nextChar());
            }
        }

        return sb.toString();
    }

    private void expectLiteral(String expected) throws IOException {
        for (int i = 0; i < expected.length(); i++) {
            int ch = nextChar();
            if (ch != expected.charAt(i)) {
                throw error("Expected literal '" + expected + "'");
            }
        }
    }

    private void pushState(byte state) {
        if (depth >= stateStack.length) {
            throw error("Maximum nesting depth exceeded (" + stateStack.length + ")");
        }
        stateStack[depth++] = state;
    }

    private void popState() {
        depth--;
    }

    private void skipWhitespace() throws IOException {
        while (true) {
            int ch = peekChar();
            if (ch == ' ' || ch == '\t' || ch == '\n' || ch == '\r') {
                nextChar();
            } else {
                return;
            }
        }
    }

    private int peekChar() throws IOException {
        if (bufPos >= bufLimit) {
            if (!refill()) {
                return -1;
            }
        }
        return buffer[bufPos];
    }

    private int nextChar() throws IOException {
        int ch = peekChar();
        if (ch == -1) {
            return -1;
        }
        bufPos++;
        if (ch == '\n') {
            line++;
            col = 1;
        } else {
            col++;
        }
        return ch;
    }

    private boolean refill() throws IOException {
        if (eof) {
            return false;
        }
        int read = reader.read(buffer, 0, buffer.length);
        if (read == -1) {
            eof = true;
            return false;
        }
        bufPos = 0;
        bufLimit = read;
        return true;
    }

    private static boolean isDigit(int ch) {
        return ch >= '0' && ch <= '9';
    }

    private JsonSaxException error(String message) {
        return new JsonSaxException(message, line, col);
    }
}
