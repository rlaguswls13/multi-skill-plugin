package com.msp.dsl.peg;

import java.util.Objects;

/**
 * Immutable result of invoking a {@link PegParser} at an input offset.
 */
public sealed interface ParseResult<T> permits ParseResult.Success, ParseResult.Failure {

    record Success<T>(T value, int nextPos) implements ParseResult<T> {
    }

    record Failure<T>(int pos, String expected) implements ParseResult<T> {
        public Failure {
            Objects.requireNonNull(expected, "expected must not be null");
        }
    }

    default boolean isSuccess() {
        return this instanceof Success<T>;
    }

    default boolean isFailure() {
        return this instanceof Failure<T>;
    }

    default T valueOrThrow() {
        if (this instanceof Success<T> s) {
            return s.value();
        }
        Failure<T> f = (Failure<T>) this;
        throw new IllegalStateException("Parse failed at position " + f.pos() + ": expected " + f.expected());
    }
}
