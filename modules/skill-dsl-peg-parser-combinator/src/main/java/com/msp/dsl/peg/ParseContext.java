package com.msp.dsl.peg;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Packrat parsing context storing the input text and the {@code (ruleId, position)} memoization table.
 */
public final class ParseContext {

    private final String input;
    private final Map<Long, ParseResult<?>> memo = new HashMap<>();
    private long memoHits = 0L;
    private long memoMisses = 0L;

    public ParseContext(String input) {
        this.input = Objects.requireNonNull(input, "input must not be null");
    }

    public String input() {
        return input;
    }

    public int length() {
        return input.length();
    }

    public long memoHits() {
        return memoHits;
    }

    public long memoMisses() {
        return memoMisses;
    }

    @SuppressWarnings("unchecked")
    <T> ParseResult<T> getMemo(int ruleId, int pos) {
        long key = packKey(ruleId, pos);
        ParseResult<?> cached = memo.get(key);
        if (cached != null) {
            memoHits++;
            return (ParseResult<T>) cached;
        }
        memoMisses++;
        return null;
    }

    void putMemo(int ruleId, int pos, ParseResult<?> result) {
        memo.put(packKey(ruleId, pos), result);
    }

    private static long packKey(int ruleId, int pos) {
        return (((long) ruleId) << 32) | (pos & 0xFFFFFFFFL);
    }
}
