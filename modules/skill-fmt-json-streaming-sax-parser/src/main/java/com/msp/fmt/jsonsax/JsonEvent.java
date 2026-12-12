package com.msp.fmt.jsonsax;

import java.math.BigDecimal;

/**
 * Immutable streaming JSON token event emitted by {@link JsonPullParser}.
 *
 * @param type   event type
 * @param text   decoded string/key text, raw number literal, {@code "true"}/{@code "false"}, {@code "null"}, or structural symbol
 * @param line   1-based line number where the token started
 * @param column 1-based column number where the token started
 */
public record JsonEvent(JsonEventType type, String text, long line, long column) {

    public String asString() {
        return text;
    }

    public long asLong() {
        return Long.parseLong(text);
    }

    public double asDouble() {
        return Double.parseDouble(text);
    }

    public BigDecimal asBigDecimal() {
        return new BigDecimal(text);
    }

    public boolean asBoolean() {
        if (type != JsonEventType.BOOLEAN) {
            throw new IllegalStateException("Event is not BOOLEAN: " + type);
        }
        return Boolean.parseBoolean(text);
    }
}
