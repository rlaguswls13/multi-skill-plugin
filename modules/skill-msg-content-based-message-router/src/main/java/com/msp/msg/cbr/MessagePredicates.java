package com.msp.msg.cbr;

import java.util.Objects;
import java.util.function.Predicate;
import java.util.regex.Pattern;

/**
 * Reusable predicate factories for header and payload matching in {@link ContentBasedMessageRouter}.
 */
public final class MessagePredicates {

    private MessagePredicates() {
    }

    public static Predicate<RoutableMessage> headerEquals(String key, String expectedValue) {
        Objects.requireNonNull(key, "key must not be null");
        Objects.requireNonNull(expectedValue, "expectedValue must not be null");
        return msg -> expectedValue.equals(msg.header(key));
    }

    public static Predicate<RoutableMessage> headerPresent(String key) {
        Objects.requireNonNull(key, "key must not be null");
        return msg -> msg.headers().containsKey(key);
    }

    public static Predicate<RoutableMessage> headerMatches(String key, String regex) {
        Objects.requireNonNull(key, "key must not be null");
        Pattern pattern = Pattern.compile(Objects.requireNonNull(regex, "regex must not be null"));
        return msg -> {
            String val = msg.header(key);
            return val != null && pattern.matcher(val).matches();
        };
    }

    public static Predicate<RoutableMessage> payloadEquals(String field, Object expectedValue) {
        Objects.requireNonNull(field, "field must not be null");
        return msg -> Objects.equals(expectedValue, msg.payloadField(field));
    }

    public static Predicate<RoutableMessage> payloadGreaterThan(String field, double threshold) {
        Objects.requireNonNull(field, "field must not be null");
        return msg -> {
            Object val = msg.payloadField(field);
            if (val instanceof Number num) {
                return num.doubleValue() > threshold;
            }
            if (val instanceof String str) {
                try {
                    return Double.parseDouble(str) > threshold;
                } catch (NumberFormatException ignored) {
                    return false;
                }
            }
            return false;
        };
    }

    public static Predicate<RoutableMessage> payloadContains(String field, String substring) {
        Objects.requireNonNull(field, "field must not be null");
        Objects.requireNonNull(substring, "substring must not be null");
        return msg -> {
            String val = msg.payloadString(field);
            return val != null && val.contains(substring);
        };
    }
}
