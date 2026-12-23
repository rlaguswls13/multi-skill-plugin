package com.msp.fin.journal;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Objects;

/**
 * Pure Java 21 standard accounting journal entry template generator (sales, refunds, PG settlements).
 */
public final class JournalEntryTemplateEngine {

    public enum Side { DEBIT, CREDIT }

    public record JournalLine(String account, Side side, BigDecimal amount) {
    }

    public record JournalEntry(String templateName, List<JournalLine> lines) {
        public boolean isBalanced() {
            BigDecimal dr = lines.stream().filter(l -> l.side() == Side.DEBIT)
                    .map(JournalLine::amount).reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal cr = lines.stream().filter(l -> l.side() == Side.CREDIT)
                    .map(JournalLine::amount).reduce(BigDecimal.ZERO, BigDecimal::add);
            return dr.compareTo(cr) == 0;
        }
    }

    private JournalEntryTemplateEngine() {
    }

    /** Generates balanced sales journal entry from tax-inclusive gross amount and VAT rate (e.g. 0.10). */
    public static JournalEntry saleWithVat(BigDecimal grossAmount, BigDecimal vatRate, int scale) {
        Objects.requireNonNull(grossAmount, "grossAmount must not be null");
        Objects.requireNonNull(vatRate, "vatRate must not be null");
        BigDecimal divisor = BigDecimal.ONE.add(vatRate);
        BigDecimal net = grossAmount.divide(divisor, scale, RoundingMode.HALF_UP);
        BigDecimal vat = grossAmount.subtract(net);
        return new JournalEntry("SALE_WITH_VAT", List.of(
                new JournalLine("AR_CLEARING", Side.DEBIT, grossAmount),
                new JournalLine("SALES_REVENUE", Side.CREDIT, net),
                new JournalLine("VAT_PAYABLE", Side.CREDIT, vat)
        ));
    }

    /** Generates balanced refund journal entry reversing revenue and VAT payable. */
    public static JournalEntry refundWithVat(BigDecimal grossRefund, BigDecimal vatRate, int scale) {
        BigDecimal divisor = BigDecimal.ONE.add(vatRate);
        BigDecimal net = grossRefund.divide(divisor, scale, RoundingMode.HALF_UP);
        BigDecimal vat = grossRefund.subtract(net);
        return new JournalEntry("REFUND_WITH_VAT", List.of(
                new JournalLine("SALES_REFUND_CONTRA", Side.DEBIT, net),
                new JournalLine("VAT_PAYABLE", Side.DEBIT, vat),
                new JournalLine("AR_CLEARING", Side.CREDIT, grossRefund)
        ));
    }

    /** Generates balanced PG settlement entry netting gateway fee from gross payout. */
    public static JournalEntry pgSettlement(BigDecimal grossAmount, BigDecimal gatewayFee) {
        BigDecimal cashReceived = grossAmount.subtract(gatewayFee);
        if (cashReceived.signum() < 0) {
            throw new IllegalArgumentException("gatewayFee cannot exceed grossAmount");
        }
        return new JournalEntry("PG_SETTLEMENT", List.of(
                new JournalLine("CASH_BANK", Side.DEBIT, cashReceived),
                new JournalLine("PG_FEE_EXPENSE", Side.DEBIT, gatewayFee),
                new JournalLine("AR_CLEARING", Side.CREDIT, grossAmount)
        ));
    }
}
