package com.msp.test.mojibake;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.UnaryOperator;

/**
 * Pure Java 21 Korean, emoji, and multilingual UTF-8 mojibake regression corpus and pipeline prober.
 */
public final class EncodingMojibakeProber {

    private static final List<String> DEFAULT_CORPUS = List.of(
            "안녕하세요 대한민국 가나다라마바사 뷁괽",
            "서울특별시 강남구 테헤란로 152 (역삼동)",
            "🚀🎉🔥👨‍👩‍👧‍👦🇰🇷",
            "日本語テスト・中文测试・한국어",
            "Café naïve résumé — €100 £50 ¥1000",
            "العربية / עברית / Ελληνικά / Кириллица"
    );

    public record ProbeReport(boolean allPassed, int testedCount, List<String> failedSamples) {
    }

    private EncodingMojibakeProber() {
    }

    public static List<String> defaultCorpus() {
        return DEFAULT_CORPUS;
    }

    public static ProbeReport verifyRoundTrip(UnaryOperator<String> pipeline) {
        Objects.requireNonNull(pipeline, "pipeline must not be null");
        List<String> failures = new ArrayList<>();
        for (String sample : DEFAULT_CORPUS) {
            String output = pipeline.apply(sample);
            if (!sample.equals(output)) {
                failures.add("Expected [" + sample + "] but got [" + output + "]");
            }
        }
        return new ProbeReport(failures.isEmpty(), DEFAULT_CORPUS.size(), List.copyOf(failures));
    }

    public static boolean looksCorrupted(String text) {
        if (text == null) return false;
        return text.indexOf('\uFFFD') >= 0 || text.contains("Ã") || text.contains("â€™");
    }
}
