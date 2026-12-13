package com.msp.dsl.peg;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BiFunction;
import java.util.function.Function;

/**
 * Composable Packrat PEG parser combinator with automatic {@code (ruleId, pos)} memoization
 * guaranteeing O(N) linear-time parsing even for backtracking grammars.
 *
 * @param <T> parsed semantic value type
 */
public final class PegParser<T> {

    @FunctionalInterface
    interface RuleFn<T> {
        ParseResult<T> parse(ParseContext ctx, int pos);
    }

    private static final AtomicInteger NEXT_RULE_ID = new AtomicInteger(1);

    private final int ruleId;
    private final RuleFn<T> rule;

    PegParser(RuleFn<T> rule) {
        this.ruleId = NEXT_RULE_ID.getAndIncrement();
        this.rule = Objects.requireNonNull(rule, "rule must not be null");
    }

    /**
     * Parses from the beginning of {@code input} using a fresh {@link ParseContext}.
     */
    public ParseResult<T> parse(String input) {
        return parse(new ParseContext(input));
    }

    /**
     * Parses from position 0 using a caller-supplied {@link ParseContext} (useful for inspecting memo stats).
     */
    public ParseResult<T> parse(ParseContext context) {
        Objects.requireNonNull(context, "context must not be null");
        return apply(context, 0);
    }

    /**
     * Parses {@code input} and verifies that the entire input was consumed.
     */
    public ParseResult<T> parseFull(String input) {
        ParseContext ctx = new ParseContext(input);
        ParseResult<T> res = apply(ctx, 0);
        if (res instanceof ParseResult.Success<T> s) {
            if (s.nextPos() != ctx.length()) {
                return new ParseResult.Failure<>(s.nextPos(), "end of input");
            }
        }
        return res;
    }

    ParseResult<T> apply(ParseContext ctx, int pos) {
        ParseResult<T> cached = ctx.getMemo(ruleId, pos);
        if (cached != null) {
            return cached;
        }
        ParseResult<T> computed = rule.parse(ctx, pos);
        ctx.putMemo(ruleId, pos, computed);
        return computed;
    }

    /**
     * Transforms a successful parse value via {@code mapper}.
     */
    public <R> PegParser<R> map(Function<T, R> mapper) {
        Objects.requireNonNull(mapper, "mapper must not be null");
        return new PegParser<>((ctx, pos) -> {
            ParseResult<T> res = this.apply(ctx, pos);
            if (res instanceof ParseResult.Success<T> s) {
                return new ParseResult.Success<>(mapper.apply(s.value()), s.nextPos());
            }
            ParseResult.Failure<T> f = (ParseResult.Failure<T>) res;
            return new ParseResult.Failure<>(f.pos(), f.expected());
        });
    }

    /**
     * Sequences this parser followed by {@code next}, combining both values via {@code combiner}.
     */
    public <U, R> PegParser<R> thenCombine(PegParser<U> next, BiFunction<T, U, R> combiner) {
        Objects.requireNonNull(next, "next must not be null");
        Objects.requireNonNull(combiner, "combiner must not be null");
        return new PegParser<>((ctx, pos) -> {
            ParseResult<T> first = this.apply(ctx, pos);
            if (first instanceof ParseResult.Failure<T> f) {
                return new ParseResult.Failure<>(f.pos(), f.expected());
            }
            ParseResult.Success<T> s1 = (ParseResult.Success<T>) first;
            ParseResult<U> second = next.apply(ctx, s1.nextPos());
            if (second instanceof ParseResult.Failure<U> f2) {
                return new ParseResult.Failure<>(f2.pos(), f2.expected());
            }
            ParseResult.Success<U> s2 = (ParseResult.Success<U>) second;
            return new ParseResult.Success<>(combiner.apply(s1.value(), s2.value()), s2.nextPos());
        });
    }

    /**
     * Sequences this parser followed by {@code ignored}, returning this parser's value.
     */
    public PegParser<T> thenLeft(PegParser<?> ignored) {
        return thenCombine(ignored, (left, right) -> left);
    }

    /**
     * Sequences this parser followed by {@code kept}, returning {@code kept}'s value.
     */
    public <U> PegParser<U> thenRight(PegParser<U> kept) {
        return thenCombine(kept, (left, right) -> right);
    }

    /**
     * Ordered choice ({@code this / alternative}): tries {@code this} first, falling back to {@code alternative} on failure.
     */
    public PegParser<T> or(PegParser<T> alternative) {
        Objects.requireNonNull(alternative, "alternative must not be null");
        return new PegParser<>((ctx, pos) -> {
            ParseResult<T> first = this.apply(ctx, pos);
            if (first.isSuccess()) {
                return first;
            }
            ParseResult<T> second = alternative.apply(ctx, pos);
            if (second.isSuccess()) {
                return second;
            }
            ParseResult.Failure<T> f1 = (ParseResult.Failure<T>) first;
            ParseResult.Failure<T> f2 = (ParseResult.Failure<T>) second;
            return f2.pos() >= f1.pos() ? f2 : f1;
        });
    }

    /**
     * Matches zero or more repetitions ({@code e*}). Stops safely if a match consumes zero characters.
     */
    public PegParser<List<T>> zeroOrMore() {
        return new PegParser<>((ctx, pos) -> {
            List<T> items = new ArrayList<>();
            int cur = pos;
            while (true) {
                ParseResult<T> res = this.apply(ctx, cur);
                if (res instanceof ParseResult.Success<T> s) {
                    if (s.nextPos() == cur) {
                        break;
                    }
                    items.add(s.value());
                    cur = s.nextPos();
                } else {
                    break;
                }
            }
            return new ParseResult.Success<>(List.copyOf(items), cur);
        });
    }

    /**
     * Matches one or more repetitions ({@code e+}).
     */
    public PegParser<List<T>> oneOrMore() {
        return new PegParser<>((ctx, pos) -> {
            ParseResult<T> first = this.apply(ctx, pos);
            if (first instanceof ParseResult.Failure<T> f) {
                return new ParseResult.Failure<>(f.pos(), f.expected());
            }
            ParseResult.Success<T> s1 = (ParseResult.Success<T>) first;
            List<T> items = new ArrayList<>();
            items.add(s1.value());
            int cur = s1.nextPos();
            while (true) {
                ParseResult<T> next = this.apply(ctx, cur);
                if (next instanceof ParseResult.Success<T> sn && sn.nextPos() > cur) {
                    items.add(sn.value());
                    cur = sn.nextPos();
                } else {
                    break;
                }
            }
            return new ParseResult.Success<>(List.copyOf(items), cur);
        });
    }

    /**
     * Matches zero or one occurrence ({@code e?}).
     */
    public PegParser<Optional<T>> optional() {
        return new PegParser<>((ctx, pos) -> {
            ParseResult<T> res = this.apply(ctx, pos);
            if (res instanceof ParseResult.Success<T> s) {
                return new ParseResult.Success<>(Optional.ofNullable(s.value()), s.nextPos());
            }
            return new ParseResult.Success<>(Optional.empty(), pos);
        });
    }

    /**
     * Positive lookahead predicate ({@code &e}): succeeds without consuming input iff {@code this} succeeds.
     */
    public PegParser<Void> andPredicate() {
        return new PegParser<>((ctx, pos) -> {
            ParseResult<T> res = this.apply(ctx, pos);
            if (res.isSuccess()) {
                return new ParseResult.Success<>(null, pos);
            }
            ParseResult.Failure<T> f = (ParseResult.Failure<T>) res;
            return new ParseResult.Failure<>(pos, "&(" + f.expected() + ")");
        });
    }

    /**
     * Negative lookahead predicate ({@code !e}): succeeds without consuming input iff {@code this} fails.
     */
    public PegParser<Void> notPredicate() {
        return new PegParser<>((ctx, pos) -> {
            ParseResult<T> res = this.apply(ctx, pos);
            if (res.isFailure()) {
                return new ParseResult.Success<>(null, pos);
            }
            return new ParseResult.Failure<>(pos, "not matching predicate");
        });
    }

    /**
     * Overrides the failure message with a human-readable label.
     */
    public PegParser<T> named(String label) {
        Objects.requireNonNull(label, "label must not be null");
        return new PegParser<>((ctx, pos) -> {
            ParseResult<T> res = this.apply(ctx, pos);
            if (res.isSuccess()) {
                return res;
            }
            return new ParseResult.Failure<>(pos, label);
        });
    }
}
