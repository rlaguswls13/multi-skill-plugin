package com.msp.fin.depreciation;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Computes annual fixed-asset depreciation schedules using Straight-Line (SLN),
 * Double-Declining Balance (DDB), or Sum-of-the-Years'-Digits (SYD) methods.
 */
public final class AssetDepreciationCalc {

    public enum Method { STRAIGHT_LINE, DOUBLE_DECLINING, SUM_OF_YEARS_DIGITS }

    public record YearEntry(int year, BigDecimal depreciation, BigDecimal accumulated, BigDecimal endingBookValue) {}

    private AssetDepreciationCalc() {}

    public static List<YearEntry> schedule(BigDecimal cost, BigDecimal salvageValue, int usefulLifeYears, Method method) {
        Objects.requireNonNull(cost, "cost");
        Objects.requireNonNull(salvageValue, "salvageValue");
        Objects.requireNonNull(method, "method");
        if (usefulLifeYears <= 0) throw new IllegalArgumentException("usefulLifeYears must be positive");
        if (cost.compareTo(salvageValue) < 0 || salvageValue.signum() < 0) {
            throw new IllegalArgumentException("cost must be >= salvageValue >= 0");
        }

        BigDecimal depreciableBase = cost.subtract(salvageValue);
        List<YearEntry> rows = new ArrayList<>(usefulLifeYears);
        BigDecimal book = cost.setScale(2, RoundingMode.HALF_EVEN);
        BigDecimal acc = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_EVEN);
        int sydTotal = usefulLifeYears * (usefulLifeYears + 1) / 2;

        for (int y = 1; y <= usefulLifeYears; y++) {
            BigDecimal dep;
            if (y == usefulLifeYears) {
                dep = book.subtract(salvageValue).setScale(2, RoundingMode.HALF_EVEN);
            } else {
                dep = switch (method) {
                    case STRAIGHT_LINE -> depreciableBase.divide(BigDecimal.valueOf(usefulLifeYears), 2, RoundingMode.HALF_EVEN);
                    case DOUBLE_DECLINING -> {
                        BigDecimal raw = book.multiply(BigDecimal.valueOf(2))
                                .divide(BigDecimal.valueOf(usefulLifeYears), 2, RoundingMode.HALF_EVEN);
                        BigDecimal maxAllowed = book.subtract(salvageValue);
                        yield raw.min(maxAllowed);
                    }
                    case SUM_OF_YEARS_DIGITS -> depreciableBase
                            .multiply(BigDecimal.valueOf(usefulLifeYears - y + 1))
                            .divide(BigDecimal.valueOf(sydTotal), 2, RoundingMode.HALF_EVEN);
                };
            }
            if (dep.signum() < 0) dep = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_EVEN);
            acc = acc.add(dep).setScale(2, RoundingMode.HALF_EVEN);
            book = book.subtract(dep).setScale(2, RoundingMode.HALF_EVEN);
            rows.add(new YearEntry(y, dep, acc, book));
        }
        return rows;
    }
}
