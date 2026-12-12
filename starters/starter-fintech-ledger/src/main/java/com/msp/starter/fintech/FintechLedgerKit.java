package com.msp.starter.fintech;

import com.msp.fin.allocator.MoneyAllocator;
import com.msp.fin.fxtriang.FxTriangulationConverter;
import com.msp.fin.iban.BicSwiftValidator;
import com.msp.fin.iban.BicValidationResult;
import com.msp.fin.iban.IbanValidationResult;
import com.msp.fin.iban.IbanValidator;
import com.msp.fin.iso4217.CurrencySpec;
import com.msp.fin.iso4217.Iso4217CurrencyRegistry;
import com.msp.fin.krincometax.IncomeTaxReport;
import com.msp.fin.krincometax.KoreanIncomeTaxCalculator;
import com.msp.fin.krincometax.TaxBracket;
import com.msp.fin.krsocialins.KoreanSocialInsuranceCalculator;
import com.msp.fin.krsocialins.SocialInsuranceDeduction;
import com.msp.fin.krsocialins.SocialInsuranceRates;
import com.msp.fin.krvat.KoreanVatCalculator;
import com.msp.fin.krvat.KrVatRoundingMode;
import com.msp.fin.krvat.VatBreakdown;
import com.msp.fin.krwht.KoreanWithholdingTaxCalculator;
import com.msp.fin.krwht.WithholdingTaxResult;
import com.msp.fin.krwht.WithholdingTaxType;
import com.msp.fin.ledger.DoubleEntryLedger;
import com.msp.fin.ledger.JournalEntry;
import com.msp.fin.ledger.Posting;
import com.msp.fin.pointfifo.PointFifoLedger;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * Unified zero-dependency facade aggregating all 10 Group G15 Fintech, Settlement,
 * Currency, Accounting &amp; Korean Tax single-skill modules.
 */
public final class FintechLedgerKit {

    private static final Iso4217CurrencyRegistry DEFAULT_CURRENCY_REGISTRY =
            Iso4217CurrencyRegistry.createDefault();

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

    // --- 6. ISO 4217 Currency Registry ---

    public static Iso4217CurrencyRegistry newCurrencyRegistry() {
        return Iso4217CurrencyRegistry.createDefault();
    }

    public static CurrencySpec currency(String alphaCode) {
        return DEFAULT_CURRENCY_REGISTRY.getByAlpha(alphaCode);
    }

    public static String formatMinorCurrency(String alphaCode, long minorAmount) {
        return DEFAULT_CURRENCY_REGISTRY.formatMinor(alphaCode, minorAmount);
    }

    public static String formatMajorCurrency(String alphaCode, BigDecimal majorAmount) {
        return DEFAULT_CURRENCY_REGISTRY.formatMajor(alphaCode, majorAmount);
    }

    // --- 7. FX Triangulation Converter ---

    public static FxTriangulationConverter newFxConverter() {
        return new FxTriangulationConverter();
    }

    public static FxTriangulationConverter newFxConverter(String pivotCurrency) {
        return new FxTriangulationConverter(pivotCurrency);
    }

    // --- 8. Korean Withholding Tax Calculator (3.3% / 8.8% / 15.4%) ---

    public static WithholdingTaxResult krWithholdingTax(long grossAmount, WithholdingTaxType type) {
        return KoreanWithholdingTaxCalculator.calculate(grossAmount, type);
    }

    public static WithholdingTaxResult krWithholdingBusiness3_3(long grossAmount) {
        return KoreanWithholdingTaxCalculator.calculateBusinessIncome(grossAmount);
    }

    public static WithholdingTaxResult krWithholdingOther8_8(long grossAmount) {
        return KoreanWithholdingTaxCalculator.calculateOtherIncome(grossAmount);
    }

    public static WithholdingTaxResult krWithholdingOther8_8(long grossAmount, boolean applySmallAmountExemption) {
        return KoreanWithholdingTaxCalculator.calculateOtherIncome(grossAmount, applySmallAmountExemption);
    }

    public static WithholdingTaxResult krWithholdingInterestDividend15_4(long grossAmount) {
        return KoreanWithholdingTaxCalculator.calculateInterestOrDividend(grossAmount);
    }

    // --- 9. Korean Comprehensive Income Tax Bracket Calculator (6% ~ 45%) ---

    public static IncomeTaxReport krComprehensiveIncomeTax(long taxableBase) {
        return KoreanIncomeTaxCalculator.standard().calculate(taxableBase);
    }

    public static KoreanIncomeTaxCalculator customIncomeTaxCalculator(
            List<TaxBracket> brackets, BigDecimal localTaxRatio) {
        return KoreanIncomeTaxCalculator.custom(brackets, localTaxRatio);
    }

    // --- 10. Korean 4대보험 Social Insurance Payroll Calculator ---

    public static SocialInsuranceDeduction krSocialInsurance(long monthlyTaxableWage) {
        return KoreanSocialInsuranceCalculator.standard().calculate(monthlyTaxableWage);
    }

    public static SocialInsuranceDeduction krSocialInsurance(long monthlyTaxableWage, SocialInsuranceRates rates) {
        return KoreanSocialInsuranceCalculator.withRates(rates).calculate(monthlyTaxableWage);
    }
}
