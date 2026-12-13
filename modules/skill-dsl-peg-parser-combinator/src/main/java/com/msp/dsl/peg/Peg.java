package com.msp.dsl.peg;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Static factory for Packrat PEG parser combinators: {@code literal}, {@code regex},
 * {@code charRange}, {@code sequence}, {@code orderedChoice}, {@code lazy}, {@code anyChar}, and {@code eof}.
 */
public final class Peg {

    private Peg() {
    }

    /** Matches an exact literal string. */
    public static PegParser<String> literal(String text) {
        Objects.requireNonNull(text, "text must not be null");
        return new PegParser<>((ctx, pos) -> {
            if (ctx.input().startsWith(text, pos)) {
                return new ParseResult.Success<>(text, pos + text.length());
            }
            return new ParseResult.Failure<>(pos, "'" + text + "'");
        });
    }

    /** Matches a regular expression anchored at the current input position. */
    public static PegParser<String> regex(String pattern) {
        Objects.requireNonNull(pattern, "pattern must not be null");
        Pattern compiled = Pattern.compile(pattern);
        return new PegParser<>((ctx, pos) -> {
            Matcher m = compiled.matcher(ctx.input());
            m.region(pos, ctx.length());
            if (m.lookingAt()) {
                return new ParseResult.Success<>(m.group(), m.end());
            }
            return new ParseResult.Failure<>(pos, "/" + pattern + "/");
        });
    }

    /** Matches a single character in the inclusive range {@code [min, max]}. */
    public static PegParser<Character> charRange(char min, char max) {
        if (min > max) {
            throw new IllegalArgumentException("min must be <= max");
        }
        return new PegParser<>((ctx, pos) -> {
            if (pos < ctx.length()) {
                char c = ctx.input().charAt(pos);
                if (c >= min && c <= max) {
                    return new ParseResult.Success<>(c, pos + 1);
                }
            }
            return new ParseResult.Failure<>(pos, "[" + min + "-" + max + "]");
        });
    }

    /** Matches any single character. */
    public static PegParser<Character> anyChar() {
        return new PegParser<>((ctx, pos) -> {
            if (pos < ctx.length()) {
                return new ParseResult.Success<>(ctx.input().charAt(pos), pos + 1);
            }
            return new ParseResult.Failure<>(pos, "any character");
        });
    }

    /** Matches end-of-input without consuming characters. */
    public static PegParser<Void> eof() {
        return new PegParser<>((ctx, pos) -> {
            if (pos == ctx.length()) {
                return new ParseResult.Success<>(null, pos);
            }
            return new ParseResult.Failure<>(pos, "end of input");
        });
    }

    /** Always succeeds with {@code value} without consuming input. */
    public static <T> PegParser<T> pure(T value) {
        return new PegParser<>((ctx, pos) -> new ParseResult.Success<>(value, pos));
    }

    /** Matches a sequence of heterogeneous parsers and collects their values into a list. */
    public static PegParser<List<Object>> sequence(PegParser<?>... parsers) {
        Objects.requireNonNull(parsers, "parsers must not be null");
        PegParser<?>[] copy = parsers.clone();
        return new PegParser<>((ctx, pos) -> {
            List<Object> values = new ArrayList<>(copy.length);
            int cur = pos;
            for (PegParser<?> p : copy) {
                ParseResult<?> res = p.apply(ctx, cur);
                if (res instanceof ParseResult.Failure<?> f) {
                    return new ParseResult.Failure<>(f.pos(), f.expected());
                }
                ParseResult.Success<?> s = (ParseResult.Success<?>) res;
                values.add(s.value());
                cur = s.nextPos();
            }
            return new ParseResult.Success<>(List.copyOf(values), cur);
        });
    }

    /** Ordered choice across multiple alternatives ({@code p1 / p2 / ... / pn}). */
    @SafeVarargs
    public static <T> PegParser<T> orderedChoice(PegParser<T>... alternatives) {
        Objects.requireNonNull(alternatives, "alternatives must not be null");
        if (alternatives.length == 0) {
            throw new IllegalArgumentException("orderedChoice requires at least one alternative");
        }
        PegParser<T>[] copy = alternatives.clone();
        return new PegParser<>((ctx, pos) -> {
            ParseResult.Failure<T> furthest = null;
            for (PegParser<T> alt : copy) {
                ParseResult<T> res = alt.apply(ctx, pos);
                if (res.isSuccess()) {
                    return res;
                }
                ParseResult.Failure<T> f = (ParseResult.Failure<T>) res;
                if (furthest == null || f.pos() > furthest.pos()) {
                    furthest = f;
                }
            }
            return furthest;
        });
    }

    /**
     * Lazily initializes a parser for mutually or self-recursive PEG grammars.
     */
    public static <T> PegParser<T> lazy(Supplier<PegParser<T>> supplier) {
        Objects.requireNonNull(supplier, "supplier must not be null");
        AtomicReference<PegParser<T>> ref = new AtomicReference<>();
        return new PegParser<>((ctx, pos) -> {
            PegParser<T> target = ref.get();
            if (target == null) {
                target = Objects.requireNonNull(supplier.get(), "lazy supplier returned null");
                ref.compareAndSet(null, target);
                target = ref.get();
            }
            return target.apply(ctx, pos);
        });
    }
}
