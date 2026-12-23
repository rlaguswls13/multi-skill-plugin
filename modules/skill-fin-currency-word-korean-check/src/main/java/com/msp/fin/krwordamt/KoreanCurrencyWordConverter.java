package com.msp.fin.krwordamt;

/**
 * Converts KRW integer amounts into formal Korean contract/check wording (e.g., "일금 일백이십만원정").
 */
public final class KoreanCurrencyWordConverter {

    private static final String[] DIGITS = {"", "일", "이", "삼", "사", "오", "육", "칠", "팔", "구"};
    private static final String[] SMALL_UNITS = {"", "십", "백", "천"};
    private static final String[] LARGE_UNITS = {"", "만", "억", "조", "경"};

    private KoreanCurrencyWordConverter() {
    }

    public static String toKoreanWords(long amount) {
        if (amount < 0) throw new IllegalArgumentException("amount must be >= 0");
        if (amount == 0) return "영";
        StringBuilder result = new StringBuilder();
        int groupIdx = 0;
        long remaining = amount;
        while (remaining > 0) {
            int chunk = (int) (remaining % 10_000);
            if (chunk > 0) {
                String chunkStr = formatChunk(chunk);
                result.insert(0, chunkStr + LARGE_UNITS[groupIdx]);
            }
            remaining /= 10_000;
            groupIdx++;
        }
        return result.toString();
    }

    public static String toFormalCheckText(long amountKrw) {
        return "일금 " + toKoreanWords(amountKrw) + "원정";
    }

    private static String formatChunk(int chunk) {
        StringBuilder sb = new StringBuilder();
        int[] d = {(chunk / 1000) % 10, (chunk / 100) % 10, (chunk / 10) % 10, chunk % 10};
        for (int i = 0; i < 4; i++) {
            if (d[i] > 0) {
                sb.append(DIGITS[d[i]]).append(SMALL_UNITS[3 - i]);
            }
        }
        return sb.toString();
    }
}
