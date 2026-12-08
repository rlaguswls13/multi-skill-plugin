package com.msp.starter.fintech;

import com.msp.fin.allocator.MoneyAllocator;
import com.msp.fin.iban.BicSwiftValidator;
import com.msp.fin.iban.BicValidationResult;
import com.msp.fin.iban.IbanValidationResult;
import com.msp.fin.iban.IbanValidator;
import com.msp.fin.krvat.KoreanVatCalculator;
import com.msp.fin.krvat.KrVatRoundingMode;
import com.msp.fin.krvat.VatBreakdown;
import com.msp.fin.ledger.DoubleEntryLedger;
import com.msp.fin.ledger.JournalEntry;
import com.msp.fin.ledger.Posting;
import com.msp.fin.pointfifo.PointFifoLedger;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * Unified zero-dependency facade aggregating all 5 Group G15 Fintech, Settlement,
 * Accounting &amp; Tax single-skill modules.
 */
public final class FintechLedgerKit {

    private FintechLedgerKit() {
    }

    // --- 1. Double-Entry Accounting Ledger ---

    public static DoubleEntryLedger newLedger() {
        return new DoubleEntryLedger();
    }

    public static Posting debit(String accountCode, long amount) {
        return Posting.debit(accountCode, amount);
    }

    public static Posting debit(String accountCode, BigDecimal amount) {
        return Posting.debit(accountCode, amount);
    }

    public static Posting credit(String accountCode, long amount) {
        return Posting.credit(accountCode, amount);
    }

    public static Posting credit(String accountCode, BigDecimal amount) {
        return Posting.credit(accountCode, amount);
    }

    public static JournalEntry journalEntry(
            String entryId, Instant postedAt, String description, String currency, List<Posting> postings) {
        return new JournalEntry(entryId, postedAt, description, currency, postings);
    }

    // --- 2. Penny-Exact Money Allocator ---

    public static long[] allocateEvenly(long minorUnits, int parts) {
        return MoneyAllocator.allocateEvenly(minorUnits, parts);
    }

    public static List<BigDecimal> allocateEvenly(BigDecimal amount, int parts, int scale) {
        return MoneyAllocator.allocateEvenly(amount, parts, scale);
    }

    public static long[] allocateByRatios(long minorUnits, long... weights) {
        return MoneyAllocator.allocateByRatios(minorUnits, weights);
    }

    public static List<BigDecimal> allocateByRatios(BigDecimal amount, List<BigDecimal> weights, int scale) {
        return MoneyAllocator.allocateByRatios(amount, weights, scale);
    }

    // --- 3. Korean VAT (10%) Calculator ---

    public static VatBreakdown krVatFromInclusive(long totalAmount) {
        return KoreanVatCalculator.fromTaxInclusive(totalAmount);
    }

    public static VatBreakdown krVatFromInclusive(long totalAmount, KrVatRoundingMode roundingMode) {
        return KoreanVatCalculator.fromTaxInclusive(totalAmount, roundingMode);
    }

    public static VatBreakdown krVatFromExclusive(long supplyPrice) {
        return KoreanVatCalculator.fromTaxExclusive(supplyPrice);
    }

    public static VatBreakdown krVatFromExclusive(long supplyPrice, KrVatRoundingMode roundingMode) {
        return KoreanVatCalculator.fromTaxExclusive(supplyPrice, roundingMode);
    }

    public static VatBreakdown krVatTaxExempt(long amount) {
        return KoreanVatCalculator.taxExempt(amount);
    }

    // --- 4. ISO 13616 IBAN & ISO 9362 BIC/SWIFT Validator ---

    public static boolean isValidIban(String iban) {
        return IbanValidator.isValid(iban);
    }

    public static IbanValidationResult validateIban(String iban) {
        return IbanValidator.validate(iban);
    }

    public static String formatIbanElectronic(String iban) {
        return IbanValidator.formatElectronic(iban);
    }

    public static String formatIbanPrint(String iban) {
        return IbanValidator.formatPrint(iban);
    }

    public static boolean isValidBic(String bic) {
        return BicSwiftValidator.isValid(bic);
    }

    public static BicValidationResult validateBic(String bic) {
        return BicSwiftValidator.validate(bic);
    }

    public static String toBic11(String bic) {
        return BicSwiftValidator.toBic11(bic);
    }

    // --- 5. FIFO Point & Mileage Ledger ---

    public static PointFifoLedger newPointLedger() {
        return new PointFifoLedger();
    }
}
