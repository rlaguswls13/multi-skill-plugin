package com.msp.fmt.jsonsax;

/**
 * Event types emitted by {@link JsonPullParser}.
 */
public enum JsonEventType {
    START_OBJECT,
    END_OBJECT,
    START_ARRAY,
    END_ARRAY,
    KEY,
    STRING,
    NUMBER,
    BOOLEAN,
    NULL
}
