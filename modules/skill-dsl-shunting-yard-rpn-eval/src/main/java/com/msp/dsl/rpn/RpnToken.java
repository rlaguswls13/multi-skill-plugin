package com.msp.dsl.rpn;

import java.util.Objects;

/**
 * Immutable token produced during tokenization and Shunting-Yard RPN conversion.
 */
public record RpnToken(Type type, String text, double numericValue) {

    public enum Type {
        NUMBER,
        VARIABLE,
        OPERATOR,
        UNARY_MINUS,
        FUNCTION,
        LPAREN,
        RPAREN
    }

    public RpnToken {
        Objects.requireNonNull(type, "type must not be null");
        Objects.requireNonNull(text, "text must not be null");
    }

    public static RpnToken number(String raw, double value) {
        return new RpnToken(Type.NUMBER, raw, value);
    }

    public static RpnToken variable(String name) {
        return new RpnToken(Type.VARIABLE, name, Double.NaN);
    }

    public static RpnToken operator(String op) {
        return new RpnToken(Type.OPERATOR, op, Double.NaN);
    }

    public static RpnToken unaryMinus() {
        return new RpnToken(Type.UNARY_MINUS, "neg", Double.NaN);
    }

    public static RpnToken function(String name) {
        return new RpnToken(Type.FUNCTION, name, Double.NaN);
    }

    public static RpnToken lparen() {
        return new RpnToken(Type.LPAREN, "(", Double.NaN);
    }

    public static RpnToken rparen() {
        return new RpnToken(Type.RPAREN, ")", Double.NaN);
    }
}
