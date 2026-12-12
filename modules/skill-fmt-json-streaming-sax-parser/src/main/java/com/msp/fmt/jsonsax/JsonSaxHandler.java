package com.msp.fmt.jsonsax;

/**
 * Callback interface for push-style streaming JSON SAX processing.
 * Implement only the callbacks you need.
 */
public interface JsonSaxHandler {

    default void onEvent(JsonEvent event) {}

    default void onStartObject() {}

    default void onEndObject() {}

    default void onStartArray() {}

    default void onEndArray() {}

    default void onKey(String key) {}

    default void onString(String value) {}

    default void onNumber(String rawNumber) {}

    default void onBoolean(boolean value) {}

    default void onNull() {}
}
