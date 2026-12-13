package com.msp.net.spf;

/**
 * SPF mechanism qualifier (RFC 7208 §4.6.2).
 */
public enum SpfQualifier {
    PASS('+'),
    FAIL('-'),
    SOFTFAIL('~'),
    NEUTRAL('?');

    private final char symbol;

    SpfQualifier(char symbol) {
        this.symbol = symbol;
    }

    public char symbol() {
        return symbol;
    }

    public static SpfQualifier fromPrefix(char c) {
        return switch (c) {
            case '+' -> PASS;
            case '-' -> FAIL;
            case '~' -> SOFTFAIL;
            case '?' -> NEUTRAL;
            default -> null;
        };
    }
}
