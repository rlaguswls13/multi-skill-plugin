package com.msp.starter.fintech;

import com.msp.fin.allocator.MoneyAllocator;
import com.msp.fin.amortization.AmortizationSchedule;
import com.msp.fin.amortization.LoanAmortizationCalculator;
import com.msp.fin.amortization.RepaymentMethod;
import com.msp.fin.cashflow.CashFlowAnalyzer;
import com.msp.fin.cashflow.DatedCashFlow;
import com.msp.fin.fxtriang.FxTriangulationConverter;
import com.msp.fin.iban.BicSwiftValidator;
import com.msp.fin.iban.BicValidationResult;
import com.msp.fin.iban.IbanValidationResult;
import com.msp.fin.iban.IbanValidator;
import com.msp.fin.interest.CompoundInterestCalculator;
import com.msp.fin.interest.CompoundingFrequency;
import com.msp.fin.interest.InterestResult;
import com.msp.fin.iso4217.CurrencySpec;
import com.msp.fin.iso4217.Iso4217CurrencyRegistry;
import com.msp.fin.krincometax.IncomeTaxReport;
import com.msp.fin.krincometax.KoreanIncomeTaxCalculator;
import com.msp.fin.krincometax.TaxBracket;
import com.msp.fin.krseverance.KoreanSeverancePayCalculator;
import com.msp.fin.krseverance.SeverancePayRequest;
import com.msp.fin.krseverance.SeverancePayResult;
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
import com.msp.fin.tieredpricing.PricingModel;
import com.msp.fin.tieredpricing.PricingQuote;
import com.msp.fin.tieredpricing.PricingTier;
import com.msp.fin.couponstack.CouponDiscountStackEngine;
import com.msp.fin.escrow.EscrowHoldCaptureFsm;
import com.msp.fin.feesplit.FeeCommissionSplitter;
import com.msp.fin.krbank.KoreanBankCodeRegistry;
import com.msp.fin.reconcile3way.ThreeWaySettlementReconciler;
import com.msp.fin.tieredpricing.TieredPricingCalculator;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Unified zero-dependency facade aggregating all 15 Group G15 Fintech, Settlement,
 * Currency, Accounting, Korean Tax &amp; Financial Modeling single-skill modules.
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

    // --- 11. Korean Statutory Severance Pay Calculator ---

    public static SeverancePayResult krSeverancePay(SeverancePayRequest request) {
        return KoreanSeverancePayCalculator.calculate(request);
    }

    public static SeverancePayResult krSeverancePay(
            LocalDate hireDate,
            LocalDate terminationDate,
            long threeMonthTotalWage,
            long annualBonus,
            long unusedAnnualLeaveAllowance,
            long ordinaryDailyWage
    ) {
        return KoreanSeverancePayCalculator.calculate(
                hireDate,
                terminationDate,
                threeMonthTotalWage,
                annualBonus,
                unusedAnnualLeaveAllowance,
                ordinaryDailyWage
        );
    }

    // --- 12. Simple / Compound Interest & Effective Annual Rate (EAR) Calculator ---

    public static InterestResult simpleInterest(
            BigDecimal principal, BigDecimal annualRate, BigDecimal years, int scale) {
        return CompoundInterestCalculator.simpleInterest(principal, annualRate, years, scale, RoundingMode.HALF_UP);
    }

    public static InterestResult compoundInterest(
            BigDecimal principal,
            BigDecimal annualRate,
            BigDecimal years,
            CompoundingFrequency frequency,
            int scale
    ) {
        return CompoundInterestCalculator.compoundInterest(
                principal, annualRate, years, frequency, scale, RoundingMode.HALF_UP);
    }

    public static BigDecimal effectiveAnnualRate(
            BigDecimal nominalAnnualRate, CompoundingFrequency frequency, int scale) {
        return CompoundInterestCalculator.effectiveAnnualRate(
                nominalAnnualRate, frequency, scale, RoundingMode.HALF_UP);
    }

    public static InterestResult futureValueWithContributions(
            BigDecimal initialPrincipal,
            BigDecimal periodicContribution,
            BigDecimal annualRate,
            int totalYears,
            CompoundingFrequency frequency,
            boolean contributionAtBeginning,
            int scale
    ) {
        return CompoundInterestCalculator.futureValueWithContributions(
                initialPrincipal,
                periodicContribution,
                annualRate,
                totalYears,
                frequency,
                contributionAtBeginning,
                scale,
                RoundingMode.HALF_UP
        );
    }

    // --- 13. Loan Amortization Schedule Generator ---

    public static AmortizationSchedule loanAmortizationSchedule(
            BigDecimal principal,
            BigDecimal annualInterestRate,
            int termMonths,
            RepaymentMethod method,
            int scale
    ) {
        return LoanAmortizationCalculator.generate(principal, annualInterestRate, termMonths, method, scale);
    }

    public static AmortizationSchedule loanAmortizationSchedule(
            BigDecimal principal,
            BigDecimal annualInterestRate,
            int termMonths,
            RepaymentMethod method,
            int scale,
            LocalDate firstPaymentDate
    ) {
        return LoanAmortizationCalculator.generate(
                principal, annualInterestRate, termMonths, method, scale, RoundingMode.HALF_UP, firstPaymentDate);
    }

    // --- 14. NPV / IRR / XIRR / MIRR / Payback Cash Flow Analyzer ---

    public static BigDecimal npv(BigDecimal discountRate, List<BigDecimal> cashFlows, int scale) {
        return CashFlowAnalyzer.npv(discountRate, cashFlows, scale, RoundingMode.HALF_UP);
    }

    public static BigDecimal irr(List<BigDecimal> cashFlows, int scale) {
        return CashFlowAnalyzer.irr(cashFlows, scale, RoundingMode.HALF_UP);
    }

    public static BigDecimal xnpv(BigDecimal annualRate, List<DatedCashFlow> cashFlows, int scale) {
        return CashFlowAnalyzer.xnpv(annualRate, cashFlows, scale, RoundingMode.HALF_UP);
    }

    public static BigDecimal xirr(List<DatedCashFlow> cashFlows, int scale) {
        return CashFlowAnalyzer.xirr(cashFlows, scale, RoundingMode.HALF_UP);
    }

    public static BigDecimal mirr(
            List<BigDecimal> cashFlows, BigDecimal financeRate, BigDecimal reinvestRate, int scale) {
        return CashFlowAnalyzer.mirr(cashFlows, financeRate, reinvestRate, scale, RoundingMode.HALF_UP);
    }

    public static Optional<BigDecimal> paybackPeriod(List<BigDecimal> cashFlows, int scale) {
        return CashFlowAnalyzer.paybackPeriod(cashFlows, scale, RoundingMode.HALF_UP);
    }

    // --- 15. Tiered SaaS Pricing Calculator ---

    public static PricingQuote calculateTieredPricing(PricingModel model, long units, List<PricingTier> tiers) {
        return TieredPricingCalculator.calculate(model, units, tiers);
    }

    public static PricingQuote calculateTieredPricing(
            PricingModel model, long units, List<PricingTier> tiers, int scale, RoundingMode roundingMode) {
        return TieredPricingCalculator.calculate(model, units, tiers, scale, roundingMode);
    }

    // --- 16. Coupon Discount Stack Engine (Batch 4) ---

    public static CouponDiscountStackEngine.DiscountResult applyCoupons(
            long orderAmount, List<CouponDiscountStackEngine.Coupon> coupons) {
        return CouponDiscountStackEngine.apply(orderAmount, coupons);
    }

    // --- 17. Escrow Hold/Capture FSM ---

    public static EscrowHoldCaptureFsm newEscrowFsm(String escrowId) {
        return new EscrowHoldCaptureFsm(escrowId);
    }

    // --- 18. 3-Way Settlement Reconciler ---

    public static ThreeWaySettlementReconciler.ReconciliationReport reconcile3Way(
            Map<String, Long> orderLedger, Map<String, Long> pgTransactions, Map<String, Long> bankStatements) {
        return ThreeWaySettlementReconciler.reconcile(orderLedger, pgTransactions, bankStatements);
    }

    // --- 19. Fee & Commission Splitter ---

    public static FeeCommissionSplitter.SplitBreakdown splitFees(
            long grossAmount, FeeCommissionSplitter.FeePolicy policy) {
        return FeeCommissionSplitter.split(grossAmount, policy);
    }

    // --- 20. Korean Bank Code Registry ---

    public static Optional<KoreanBankCodeRegistry.BankInfo> findKoreanBank(String code) {
        return KoreanBankCodeRegistry.findByCode(code);
    }

    // --- 21. Credit Card BIN Classifier (Batch 5) ---

    public static com.msp.fin.binclass.CardBinClassifier.BinInfo classifyCardBin(String panOrBin) {
        return com.msp.fin.binclass.CardBinClassifier.classify(panOrBin);
    }

    // --- 22. Bankers Rounding Policy (Batch 5) ---

    public static BigDecimal roundUsdBankers(BigDecimal amount) {
        return com.msp.fin.rounding.BankersRoundingPolicy.usdBankers().round(amount);
    }

    // --- 23. Invoice Number Sequencer (Batch 5) ---

    public static com.msp.fin.invoice.InvoiceNumberSequencer newInvoiceSequencer(String prefix, int width) {
        return new com.msp.fin.invoice.InvoiceNumberSequencer(prefix, width);
    }

    // --- 24. Subscription MRR/ARR Calculator (Batch 5) ---

    public static com.msp.fin.saasmetrics.SubscriptionMrrArrCalc.SaasSnapshot calculateSaasMrrArr(
            List<com.msp.fin.saasmetrics.SubscriptionMrrArrCalc.Subscription> subscriptions) {
        return com.msp.fin.saasmetrics.SubscriptionMrrArrCalc.calculate(subscriptions);
    }

    // --- 25. Fixed Asset Depreciation Calculator (Batch 5) ---

    public static List<com.msp.fin.depreciation.AssetDepreciationCalc.YearEntry> depreciationSchedule(
            BigDecimal cost, BigDecimal salvage, int usefulLifeYears,
            com.msp.fin.depreciation.AssetDepreciationCalc.Method method) {
        return com.msp.fin.depreciation.AssetDepreciationCalc.schedule(cost, salvage, usefulLifeYears, method);
    }

    // --- 26. FIFO / LIFO / Avg Inventory Costing (Batch 6) ---

    public static com.msp.fin.inventory.InventoryCostingEngine newInventoryCosting(
            com.msp.fin.inventory.InventoryCostingEngine.Method method) {
        return new com.msp.fin.inventory.InventoryCostingEngine(method);
    }

    // --- 27. Limit Order Book Matching Engine (Batch 6) ---

    public static com.msp.fin.orderbook.OrderBookMatchingLite newOrderBook() {
        return new com.msp.fin.orderbook.OrderBookMatchingLite();
    }

    // --- 28. OHLCV Candlestick Builder (Batch 6) ---

    public static com.msp.fin.ohlcv.OhlcvCandlestickBuilder newOhlcvBuilder(java.time.Duration interval) {
        return new com.msp.fin.ohlcv.OhlcvCandlestickBuilder(interval);
    }

    // --- 29. Technical Indicators (SMA/EMA/RSI/Bollinger) (Batch 6) ---

    public static double[] sma(double[] prices, int period) {
        return com.msp.fin.ta.TechnicalIndicatorsTa.sma(prices, period);
    }

    public static double rsi(double[] prices, int period) {
        return com.msp.fin.ta.TechnicalIndicatorsTa.rsi(prices, period);
    }

    // --- 30. VWAP / TWAP Execution Calculator (Batch 6) ---

    public static double vwap(List<com.msp.fin.vwap.VwapTwapCalculator.TradeSlice> slices) {
        return com.msp.fin.vwap.VwapTwapCalculator.vwap(slices);
    }

    // --- 31. Portfolio Sharpe & Drawdown Analyzer (Batch 7) ---

    public static com.msp.fin.portfolio.PortfolioSharpeDrawdownAnalyzer.PerformanceReport analyzePortfolio(
            double[] periodicReturns, double annualRiskFreeRate, int periodsPerYear) {
        return com.msp.fin.portfolio.PortfolioSharpeDrawdownAnalyzer.analyzeReturns(
                periodicReturns, annualRiskFreeRate, periodsPerYear);
    }

    // --- 32. Value-at-Risk (VaR 95%/99%) Calculator (Batch 7) ---

    public static com.msp.fin.varcalc.ValueAtRiskCalculator.VarReport computeVar(
            double portfolioValue, double[] dailyReturns,
            com.msp.fin.varcalc.ValueAtRiskCalculator.ConfidenceLevel confidence) {
        return com.msp.fin.varcalc.ValueAtRiskCalculator.compute(portfolioValue, dailyReturns, confidence);
    }

    // --- 33. AML Velocity & Structuring Checker (Batch 7) ---

    public static com.msp.fin.aml.AmlVelocityRuleChecker.AmlResult evaluateAml(
            com.msp.fin.aml.AmlVelocityRuleChecker.Transfer candidate,
            List<com.msp.fin.aml.AmlVelocityRuleChecker.Transfer> history,
            com.msp.fin.aml.AmlVelocityRuleChecker.Policy policy) {
        return com.msp.fin.aml.AmlVelocityRuleChecker.evaluate(candidate, history, policy);
    }

    // --- 34. Fraud Velocity Risk Scorer (FDS) (Batch 7) ---

    public static com.msp.fin.fds.FraudVelocityRiskScorer newFraudRiskScorer(java.time.Duration window) {
        return new com.msp.fin.fds.FraudVelocityRiskScorer(window);
    }

    // --- 35. Chargeback Dispute Tracker (Batch 7) ---

    public static com.msp.fin.chargeback.ChargebackDisputeTracker newChargebackTracker(java.time.Clock clock) {
        return new com.msp.fin.chargeback.ChargebackDisputeTracker(clock);
    }

    // --- 36–40. Batch 8 Expansion ---

    public static com.msp.fin.dunning.DunningRetryScheduler standardDunningScheduler() {
        return com.msp.fin.dunning.DunningRetryScheduler.standardSaas();
    }

    public static com.msp.fin.taxnexus.TaxNexusRateResolver newTaxNexusResolver() {
        return new com.msp.fin.taxnexus.TaxNexusRateResolver();
    }

    public static com.msp.fin.krcashreceipt.KrCashReceiptValidator.ValidationResult validateKoreanCashReceipt(String raw) {
        return com.msp.fin.krcashreceipt.KrCashReceiptValidator.validate(raw);
    }

    public static boolean isValidKoreanCorpRegNumber(String raw) {
        return com.msp.fin.krcorpreg.KrCorporateRegNumberValidator.isValid(raw);
    }

    public static String toKoreanCheckAmount(long amountKrw) {
        return com.msp.fin.krwordamt.KoreanCurrencyWordConverter.toFormalCheckText(amountKrw);
    }

    // --- 41–45. Batch 9 Expansion ---

    public static com.msp.fin.trialbal.TrialBalanceVerifier.TrialBalanceReport verifyTrialBalance(
            List<com.msp.fin.trialbal.TrialBalanceVerifier.AccountLine> lines) {
        return com.msp.fin.trialbal.TrialBalanceVerifier.verify(lines);
    }

    public static com.msp.fin.journal.JournalEntryTemplateEngine.JournalEntry saleJournalWithVat(
            BigDecimal grossAmount, BigDecimal vatRate, int scale) {
        return com.msp.fin.journal.JournalEntryTemplateEngine.saleWithVat(grossAmount, vatRate, scale);
    }

    public static List<com.msp.fin.splitbill.SplitBillDebtSimplifier.Transfer> simplifyGroupDebts(
            Map<String, BigDecimal> netBalances) {
        return com.msp.fin.splitbill.SplitBillDebtSimplifier.simplify(netBalances);
    }

    public static com.msp.fin.usagemeter.UsageMeterAggregator newUsageMeterAggregator() {
        return new com.msp.fin.usagemeter.UsageMeterAggregator();
    }

    public static com.msp.fin.walletguard.PrepaidWalletBalanceGuard newPrepaidWallet(BigDecimal initialBalance) {
        return new com.msp.fin.walletguard.PrepaidWalletBalanceGuard(initialBalance);
    }

    // --- 46–50. Batch 10 Expansion ---

    public static String generateVoucherCode(String prefix, int bodyLength, java.util.Random random) {
        return com.msp.fin.giftcard.GiftCardVoucherGenerator.generate(prefix, bodyLength, random);
    }

    public static double bondPrice(double faceValue, double couponRate, double ytm, int years, int freq) {
        return com.msp.fin.bondyield.BondYieldPriceCalculator.price(faceValue, couponRate, ytm, years, freq);
    }

    public static double blackScholesCall(double spot, double strike, double years, double rate, double sigma) {
        return com.msp.fin.blackscholes.BlackScholesOptionCalculator.callPrice(spot, strike, years, rate, sigma);
    }

    public static BigDecimal prorateSalary(BigDecimal monthlySalary, int totalDays, int workedDays, int scale) {
        return com.msp.fin.proratedpay.ProratedSalaryCalculator.prorate(monthlySalary, totalDays, workedDays, scale);
    }

    public static com.msp.fin.finratio.FinancialRatioAnalyzer.Ratios analyzeFinancialRatios(
            com.msp.fin.finratio.FinancialRatioAnalyzer.Statements statements) {
        return com.msp.fin.finratio.FinancialRatioAnalyzer.analyze(statements);
    }
}
