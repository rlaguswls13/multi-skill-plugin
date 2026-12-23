package com.msp.starter.fintech;

import com.msp.fin.amortization.AmortizationSchedule;
import com.msp.fin.amortization.RepaymentMethod;
import com.msp.fin.cashflow.DatedCashFlow;
import com.msp.fin.fxtriang.FxConversionResult;
import com.msp.fin.fxtriang.FxSide;
import com.msp.fin.fxtriang.FxTriangulationConverter;
import com.msp.fin.interest.CompoundingFrequency;
import com.msp.fin.interest.InterestResult;
import com.msp.fin.iso4217.Iso4217CurrencyRegistry;
import com.msp.fin.krincometax.IncomeTaxReport;
import com.msp.fin.krseverance.SeverancePayResult;
import com.msp.fin.krsocialins.SocialInsuranceDeduction;
import com.msp.fin.krsocialins.SocialInsuranceRates;
import com.msp.fin.krvat.KrVatRoundingMode;
import com.msp.fin.krvat.VatBreakdown;
import com.msp.fin.krwht.WithholdingTaxResult;
import com.msp.fin.ledger.Account;
import com.msp.fin.ledger.AccountType;
import com.msp.fin.ledger.DoubleEntryLedger;
import com.msp.fin.ledger.TrialBalance;
import com.msp.fin.pointfifo.DeductionResult;
import com.msp.fin.pointfifo.PointFifoLedger;
import com.msp.fin.tieredpricing.PricingModel;
import com.msp.fin.tieredpricing.PricingQuote;
import com.msp.fin.tieredpricing.PricingTier;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FintechLedgerKitTest {

    @Test
    void doubleEntryLedgerViaFacade() {
        DoubleEntryLedger ledger = FintechLedgerKit.newLedger();
        ledger.registerAccount(new Account("1010", "PG Clearing Cash", AccountType.ASSET, "KRW"));
        ledger.registerAccount(new Account("4010", "Platform Revenue", AccountType.REVENUE, "KRW"));
        ledger.registerAccount(new Account("2110", "VAT Payable", AccountType.LIABILITY, "KRW"));

        ledger.post(FintechLedgerKit.journalEntry(
                "JE-ORDER-1",
                Instant.parse("2026-03-01T09:00:00Z"),
                "Order settlement",
                "KRW",
                List.of(
                        FintechLedgerKit.debit("1010", 55_000),
                        FintechLedgerKit.credit("4010", 50_000),
                        FintechLedgerKit.credit("2110", 5_000)
                )));

        TrialBalance tb = ledger.trialBalance("KRW");
        assertTrue(tb.balanced());
        assertEquals(0, new BigDecimal("55000").compareTo(tb.totalDebits()));
        assertTrue(ledger.verifyAccountingEquation("KRW"));
    }

    @Test
    void moneyAllocatorViaFacade() {
        long[] split = FintechLedgerKit.allocateByRatios(10_000L, 85, 15);
        assertArrayEquals(new long[]{8_500L, 1_500L}, split);

        List<BigDecimal> even = FintechLedgerKit.allocateEvenly(new BigDecimal("100.00"), 3, 2);
        assertEquals(List.of(
                new BigDecimal("33.34"),
                new BigDecimal("33.33"),
                new BigDecimal("33.33")), even);
    }

    @Test
    void koreanVatCalculatorViaFacade() {
        VatBreakdown rev = FintechLedgerKit.krVatFromInclusive(10_000L, KrVatRoundingMode.HALF_UP);
        assertEquals(9_091L, rev.supplyPrice());
        assertEquals(909L, rev.vatAmount());

        VatBreakdown fwd = FintechLedgerKit.krVatFromExclusive(25L, KrVatRoundingMode.BANKERS);
        assertEquals(2L, fwd.vatAmount());
        assertEquals(27L, fwd.totalAmount());
    }

    @Test
    void ibanAndBicValidationViaFacade() {
        assertTrue(FintechLedgerKit.isValidIban("DE89 3704 0044 0532 0130 00"));
        assertEquals("DE89 3704 0044 0532 0130 00",
                FintechLedgerKit.formatIbanPrint("de89370400440532013000"));
        assertFalse(FintechLedgerKit.isValidIban("DE89 3704 0044 0532 0130 99"));

        assertTrue(FintechLedgerKit.isValidBic("DEUTDEFF"));
        assertEquals("DEUTDEFFXXX", FintechLedgerKit.toBic11("deutdeff"));
        assertFalse(FintechLedgerKit.isValidBic("1234DEFF"));
    }

    @Test
    void pointFifoLedgerViaFacade() {
        PointFifoLedger points = FintechLedgerKit.newPointLedger();
        points.earn("P-1", 1000, LocalDate.of(2026, 1, 1), LocalDate.of(2026, 6, 30), "Welcome");
        points.earn("P-2", 500, LocalDate.of(2026, 2, 1), LocalDate.of(2026, 3, 31), "Event");

        DeductionResult res = points.deduct("USE-1", 600, LocalDate.of(2026, 2, 15));
        assertEquals("P-2", res.allocations().get(0).lotId());
        assertEquals(500, res.allocations().get(0).deductedAmount());
        assertEquals("P-1", res.allocations().get(1).lotId());
        assertEquals(100, res.allocations().get(1).deductedAmount());
        assertEquals(900, res.remainingBalance());
    }

    @Test
    void endToEndMarketplaceSettlementFlowCombiningAllFiveSkills() {
        // 1. Validate cross-border seller IBAN & BIC before payout
        assertTrue(FintechLedgerKit.isValidIban("NL91 ABNA 0417 1643 00"));
        assertTrue(FintechLedgerKit.isValidBic("ABNANL2A"));

        // 2. Customer pays 100,000 KRW (tax-inclusive) using 3,000 FIFO points + 97,000 KRW cash
        PointFifoLedger points = FintechLedgerKit.newPointLedger();
        points.earn("LOT-PROMO", 3_000, LocalDate.of(2026, 1, 1), LocalDate.of(2026, 4, 30), "Promo");
        DeductionResult pointUse = points.deduct("ORD-999", 3_000, LocalDate.of(2026, 3, 15));
        assertEquals(0, pointUse.remainingBalance());

        // 3. Reverse-calculate Korean VAT (10%) on 100,000 KRW total order
        VatBreakdown vat = FintechLedgerKit.krVatFromInclusive(100_000L, KrVatRoundingMode.HALF_UP);
        assertEquals(90_909L, vat.supplyPrice());
        assertEquals(9_091L, vat.vatAmount());

        // 4. Split supply price 85% seller payout / 15% platform fee penny-exact
        long[] split = FintechLedgerKit.allocateByRatios(vat.supplyPrice(), 85, 15);
        assertEquals(vat.supplyPrice(), split[0] + split[1]);

        // 5. Record balanced double-entry journal entry in ledger
        DoubleEntryLedger ledger = FintechLedgerKit.newLedger();
        ledger.registerAccount(new Account("1010", "Cash", AccountType.ASSET, "KRW"));
        ledger.registerAccount(new Account("2200", "Point Liability", AccountType.LIABILITY, "KRW"));
        ledger.registerAccount(new Account("2110", "VAT Payable", AccountType.LIABILITY, "KRW"));
        ledger.registerAccount(new Account("2150", "Seller Payout Payable", AccountType.LIABILITY, "KRW"));
        ledger.registerAccount(new Account("4010", "Platform Commission Revenue", AccountType.REVENUE, "KRW"));

        ledger.post(FintechLedgerKit.journalEntry(
                "JE-ORD-999",
                Instant.parse("2026-03-15T12:00:00Z"),
                "Marketplace order #999 settlement",
                "KRW",
                List.of(
                        FintechLedgerKit.debit("1010", 97_000L),
                        FintechLedgerKit.debit("2200", 3_000L),
                        FintechLedgerKit.credit("2150", split[0]),
                        FintechLedgerKit.credit("4010", split[1]),
                        FintechLedgerKit.credit("2110", vat.vatAmount())
                )));

        assertTrue(ledger.trialBalance("KRW").balanced());
        assertTrue(ledger.verifyAccountingEquation("KRW"));
    }

    @Test
    void iso4217CurrencyRegistryViaFacade() {
        assertEquals("₩1,250,000", FintechLedgerKit.formatMinorCurrency("KRW", 1_250_000L));
        assertEquals("$49.99", FintechLedgerKit.formatMinorCurrency("USD", 4_999L));
        assertEquals(3, FintechLedgerKit.currency("KWD").minorUnits());

        Iso4217CurrencyRegistry custom = FintechLedgerKit.newCurrencyRegistry();
        custom.registerCustom("BTC", 0, 8, "₿", "Bitcoin");
        assertEquals("₿0.50000000", custom.formatMinor("BTC", 50_000_000L));
    }

    @Test
    void fxTriangulationConverterViaFacade() {
        FxTriangulationConverter fx = FintechLedgerKit.newFxConverter("USD");
        fx.registerRate("USD", "KRW", new BigDecimal("1400.00"), 20);
        fx.registerRate("USD", "EUR", new BigDecimal("0.92"), 20);

        FxConversionResult res = fx.convert(new BigDecimal("1400000"), "KRW", "EUR", 2, FxSide.MID);
        assertEquals(new BigDecimal("920.00"), res.convertedAmount());
        assertEquals(List.of("KRW", "USD", "EUR"), res.route());
        assertTrue(res.isTriangulated());
    }

    @Test
    void koreanWithholdingTaxViaFacade() {
        WithholdingTaxResult biz = FintechLedgerKit.krWithholdingBusiness3_3(1_000_000L);
        assertEquals(33_000L, biz.totalWithholdingTax());
        assertEquals(967_000L, biz.netPayAmount());

        WithholdingTaxResult other = FintechLedgerKit.krWithholdingOther8_8(1_000_000L);
        assertEquals(88_000L, other.totalWithholdingTax());
        assertEquals(912_000L, other.netPayAmount());

        WithholdingTaxResult exempt = FintechLedgerKit.krWithholdingOther8_8(125_000L, true);
        assertTrue(exempt.smallAmountExempt());
        assertEquals(0L, exempt.totalWithholdingTax());

        WithholdingTaxResult div = FintechLedgerKit.krWithholdingInterestDividend15_4(1_000_000L);
        assertEquals(154_000L, div.totalWithholdingTax());
    }

    @Test
    void koreanIncomeTaxBracketsViaFacade() {
        IncomeTaxReport report = FintechLedgerKit.krComprehensiveIncomeTax(80_000_000L);
        assertEquals(3, report.appliedBracketIndex());
        assertEquals(13_440_000L, report.nationalIncomeTax());
        assertEquals(1_344_000L, report.localIncomeTax());
        assertEquals(14_784_000L, report.totalTax());
        assertEquals(new BigDecimal("0.24"), report.marginalRate());
    }

    @Test
    void koreanSocialInsuranceAndPayrollLedgerFlowViaFacade() {
        SocialInsuranceDeduction payroll = FintechLedgerKit.krSocialInsurance(4_000_000L);
        assertEquals(376_160L, payroll.totalEmployeeDeduction());
        assertEquals(386_160L, payroll.totalEmployerContribution());
        assertEquals(3_623_840L, payroll.netAfterInsurance());

        // Custom rate table check
        SocialInsuranceDeduction custom = FintechLedgerKit.krSocialInsurance(
                4_000_000L,
                SocialInsuranceRates.standard2025().withEmploymentEmployerRate(new BigDecimal("0.0175")));
        assertEquals(70_000L, custom.employmentInsurance().employer());

        // Post balanced payroll journal entry using DoubleEntryLedger + ISO4217 formatting
        DoubleEntryLedger ledger = FintechLedgerKit.newLedger();
        ledger.registerAccount(new Account("5010", "Salary Expense", AccountType.EXPENSE, "KRW"));
        ledger.registerAccount(new Account("2120", "Social Insurance Payable", AccountType.LIABILITY, "KRW"));
        ledger.registerAccount(new Account("1010", "Bank Cash", AccountType.ASSET, "KRW"));

        ledger.post(FintechLedgerKit.journalEntry(
                "JE-PAYROLL-202603",
                Instant.parse("2026-03-25T09:00:00Z"),
                "Monthly payroll for " + FintechLedgerKit.formatMinorCurrency("KRW", payroll.monthlyTaxableWage()),
                "KRW",
                List.of(
                        FintechLedgerKit.debit("5010", payroll.monthlyTaxableWage()),
                        FintechLedgerKit.credit("2120", payroll.totalEmployeeDeduction()),
                        FintechLedgerKit.credit("1010", payroll.netAfterInsurance())
                )));
        assertTrue(ledger.trialBalance("KRW").balanced());
        assertTrue(ledger.verifyAccountingEquation("KRW"));
    }

    @Test
    void koreanSeverancePayViaFacade() {
        SeverancePayResult res = FintechLedgerKit.krSeverancePay(
                LocalDate.of(2024, 1, 1),
                LocalDate.of(2026, 1, 1),
                9_200_000L,
                0L,
                0L,
                0L
        );
        assertTrue(res.eligible());
        assertEquals(731L, res.employmentDays());
        assertEquals(6_008_219L, res.severancePay());
    }

    @Test
    void compoundInterestAndEarViaFacade() {
        InterestResult res = FintechLedgerKit.compoundInterest(
                new BigDecimal("10000.00"),
                new BigDecimal("0.06"),
                new BigDecimal("5"),
                CompoundingFrequency.MONTHLY,
                2
        );
        assertEquals(new BigDecimal("13488.50"), res.futureValue());
        assertEquals(new BigDecimal("0.126825"),
                FintechLedgerKit.effectiveAnnualRate(new BigDecimal("0.12"), CompoundingFrequency.MONTHLY, 6));
    }

    @Test
    void loanAmortizationScheduleViaFacade() {
        AmortizationSchedule schedule = FintechLedgerKit.loanAmortizationSchedule(
                new BigDecimal("10000000"),
                new BigDecimal("0.06"),
                12,
                RepaymentMethod.EQUAL_INSTALLMENT,
                0,
                LocalDate.of(2026, 1, 25)
        );
        assertEquals(12, schedule.installments().size());
        assertEquals(0, BigDecimal.ZERO.compareTo(schedule.installments().get(11).endingBalance()));
        assertEquals(0, new BigDecimal("10000000").compareTo(schedule.totalPrincipal()));
    }

    @Test
    void cashFlowNpvIrrXirrViaFacade() {
        List<BigDecimal> cfs = List.of(
                new BigDecimal("-1000"),
                new BigDecimal("400"),
                new BigDecimal("400"),
                new BigDecimal("400")
        );
        BigDecimal irr = FintechLedgerKit.irr(cfs, 6);
        assertEquals(new BigDecimal("0.097010"), irr);
        assertEquals(new BigDecimal("0.00"), FintechLedgerKit.npv(irr, cfs, 2));

        BigDecimal xirr = FintechLedgerKit.xirr(List.of(
                DatedCashFlow.of(LocalDate.of(2025, 1, 1), "-10000"),
                DatedCashFlow.of(LocalDate.of(2026, 1, 1), "11000")
        ), 4);
        assertEquals(new BigDecimal("0.1000"), xirr);

        Optional<BigDecimal> payback = FintechLedgerKit.paybackPeriod(cfs, 2);
        assertTrue(payback.isPresent());
        assertEquals(new BigDecimal("2.50"), payback.get());
    }

    @Test
    void tieredSaaSPricingAndVatInvoiceFlowViaFacade() {
        List<PricingTier> tiers = List.of(
                PricingTier.of(1, 100L, "1000"),
                PricingTier.unbounded(101, "800")
        );
        PricingQuote quote = FintechLedgerKit.calculateTieredPricing(
                PricingModel.GRADUATED, 150, tiers, 0, RoundingMode.HALF_UP);
        // 100*1000 + 50*800 = 140,000 KRW (supply price)
        assertEquals(new BigDecimal("140000"), quote.totalAmount());

        VatBreakdown invoice = FintechLedgerKit.krVatFromExclusive(quote.totalAmount().longValueExact());
        assertEquals(140_000L, invoice.supplyPrice());
        assertEquals(14_000L, invoice.vatAmount());
        assertEquals(154_000L, invoice.totalAmount());
    }

    @Test
    void batch4FintechSkillsViaFacade() {
        var couponRes = FintechLedgerKit.applyCoupons(20_000, List.of(
                new com.msp.fin.couponstack.CouponDiscountStackEngine.Coupon(
                        "SAVE10", com.msp.fin.couponstack.CouponDiscountStackEngine.DiscountType.PERCENTAGE_BPS,
                        1000, 10_000, 5_000, true, 1)));
        assertEquals(18_000L, couponRes.finalAmount());

        var escrow = FintechLedgerKit.newEscrowFsm("e-1");
        escrow.hold(10_000);
        assertEquals(com.msp.fin.escrow.EscrowHoldCaptureFsm.State.CAPTURED, escrow.capture(10_000).state());

        var recon = FintechLedgerKit.reconcile3Way(
                java.util.Map.of("t1", 5_000L), java.util.Map.of("t1", 5_000L), java.util.Map.of("t1", 5_000L));
        assertTrue(recon.isClean());

        var split = FintechLedgerKit.splitFees(100_000,
                new com.msp.fin.feesplit.FeeCommissionSplitter.FeePolicy(500, 0, 300, 1000));
        assertTrue(split.isBalanced());

        assertEquals("국민은행", FintechLedgerKit.findKoreanBank("004").orElseThrow().koreanName());
    }

    @Test
    void batch5FintechSkillsViaFacade() {
        assertEquals(com.msp.fin.binclass.CardBinClassifier.CardNetwork.VISA,
                FintechLedgerKit.classifyCardBin("4111111111111111").network());
        assertEquals(new BigDecimal("2.34"), FintechLedgerKit.roundUsdBankers(new BigDecimal("2.345")));

        String inv = FintechLedgerKit.newInvoiceSequencer("INV", 4).next(LocalDate.of(2026, 12, 15));
        assertTrue(com.msp.fin.invoice.InvoiceNumberSequencer.verifyCheckDigit(inv));

        var snap = FintechLedgerKit.calculateSaasMrrArr(List.of(
                new com.msp.fin.saasmetrics.SubscriptionMrrArrCalc.Subscription(
                        "c1", new BigDecimal("1200"), com.msp.fin.saasmetrics.SubscriptionMrrArrCalc.BillingCycle.ANNUAL, true)));
        assertEquals(new BigDecimal("100.00"), snap.mrr());

        var dep = FintechLedgerKit.depreciationSchedule(new BigDecimal("1000"), new BigDecimal("100"), 3,
                com.msp.fin.depreciation.AssetDepreciationCalc.Method.STRAIGHT_LINE);
        assertEquals(new BigDecimal("300.00"), dep.get(0).depreciation());
    }

    @Test
    void batch6FintechSkillsViaFacade() {
        var inv = FintechLedgerKit.newInventoryCosting(com.msp.fin.inventory.InventoryCostingEngine.Method.FIFO);
        inv.purchase(10, new BigDecimal("5.00"));
        assertEquals(new BigDecimal("25.00"), inv.sell(5));

        var book = FintechLedgerKit.newOrderBook();
        book.submitLimitOrder("s1", com.msp.fin.orderbook.OrderBookMatchingLite.Side.SELL, 100, 5);
        assertEquals(1, book.submitLimitOrder("b1", com.msp.fin.orderbook.OrderBookMatchingLite.Side.BUY, 100, 5).size());

        var ohlcv = FintechLedgerKit.newOhlcvBuilder(java.time.Duration.ofMinutes(1));
        ohlcv.addTick(new com.msp.fin.ohlcv.OhlcvCandlestickBuilder.Tick(Instant.parse("2026-01-01T00:00:10Z"), 100, 2));
        assertEquals(1, ohlcv.buildCandles().size());

        assertEquals(20.0, FintechLedgerKit.sma(new double[]{10, 20, 30}, 3)[0], 1e-9);
        assertEquals(105.0, FintechLedgerKit.vwap(List.of(
                new com.msp.fin.vwap.VwapTwapCalculator.TradeSlice(100, 1, 1000),
                new com.msp.fin.vwap.VwapTwapCalculator.TradeSlice(110, 1, 1000))), 1e-9);
    }

    @Test
    void batch7FintechSkillsViaFacade() {
        var perf = FintechLedgerKit.analyzePortfolio(new double[]{0.02, -0.01, 0.03}, 0.02, 252);
        assertTrue(perf.cumulativeReturn() > 0.03);

        var varRep = FintechLedgerKit.computeVar(100_000.0,
                new double[]{-0.03, -0.01, 0.0, 0.01, 0.02},
                com.msp.fin.varcalc.ValueAtRiskCalculator.ConfidenceLevel.CL_95);
        assertTrue(varRep.historicalVarAmount() > 0.0);

        Instant now = Instant.parse("2026-01-01T00:00:00Z");
        var aml = FintechLedgerKit.evaluateAml(
                new com.msp.fin.aml.AmlVelocityRuleChecker.Transfer("a1", 15_000_000L, now),
                List.of(),
                new com.msp.fin.aml.AmlVelocityRuleChecker.Policy(10_000_000L, 30_000_000L, java.time.Duration.ofHours(24), 3));
        assertTrue(aml.flagged());

        var fds = FintechLedgerKit.newFraudRiskScorer(java.time.Duration.ofMinutes(5));
        assertEquals(com.msp.fin.fds.FraudVelocityRiskScorer.Action.ALLOW,
                fds.scoreAndRecord(new com.msp.fin.fds.FraudVelocityRiskScorer.PaymentAttempt("1.1.1.1", "c1", "d1", 1000, now)).action());

        var cb = FintechLedgerKit.newChargebackTracker(java.time.Clock.fixed(now, java.time.ZoneOffset.UTC));
        assertEquals(com.msp.fin.chargeback.ChargebackDisputeTracker.State.OPENED,
                cb.open("dp-1", "o1", 5000, "10.4", now.plusSeconds(600)).state());
    }

    @Test
    void batch8FintechSkillsViaFacade() {
        assertEquals(com.msp.fin.dunning.DunningRetryScheduler.NextAction.RETRY_SCHEDULED,
                FintechLedgerKit.standardDunningScheduler().onPaymentFailed(0, Instant.EPOCH).action());

        var tax = FintechLedgerKit.newTaxNexusResolver().addRule("KR", "*", "*", "0.10", "VAT")
                .calculate(new BigDecimal("1000"), "KR", "*", "*", 0);
        assertEquals(new BigDecimal("100"), tax.taxAmount());

        assertTrue(FintechLedgerKit.validateKoreanCashReceipt("010-1234-5678").valid());

        String corp12 = "110111000012";
        String corp13 = corp12 + com.msp.fin.krcorpreg.KrCorporateRegNumberValidator.computeCheckDigit(corp12);
        assertTrue(FintechLedgerKit.isValidKoreanCorpRegNumber(corp13));
        assertEquals("일금 일백이십만원정", FintechLedgerKit.toKoreanCheckAmount(1_200_000L));
    }

    @Test
    void batch9FintechSkillsViaFacade() {
        assertTrue(FintechLedgerKit.verifyTrialBalance(List.of(
                new com.msp.fin.trialbal.TrialBalanceVerifier.AccountLine("101", "Cash", new BigDecimal("100"), BigDecimal.ZERO),
                new com.msp.fin.trialbal.TrialBalanceVerifier.AccountLine("401", "Rev", BigDecimal.ZERO, new BigDecimal("100"))
        )).balanced());

        assertTrue(FintechLedgerKit.saleJournalWithVat(new BigDecimal("1100"), new BigDecimal("0.10"), 0).isBalanced());
        assertEquals(1, FintechLedgerKit.simplifyGroupDebts(
                java.util.Map.of("A", new BigDecimal("50"), "B", new BigDecimal("-50"))).size());

        var meter = FintechLedgerKit.newUsageMeterAggregator();
        meter.record("c1", 10);
        assertEquals(10L, meter.totalUnits("c1"));

        var wallet = FintechLedgerKit.newPrepaidWallet(new BigDecimal("500"));
        assertTrue(wallet.hold("h1", new BigDecimal("200")));
        assertTrue(wallet.capture("h1"));
        assertEquals(0, wallet.totalBalance().compareTo(new BigDecimal("300")));
    }

    @Test
    void batch10FintechSkillsViaFacade() {
        String code = FintechLedgerKit.generateVoucherCode("GC", 8, new java.util.Random(1L));
        assertTrue(com.msp.fin.giftcard.GiftCardVoucherGenerator.isValid(code));
        assertEquals(1000.0, FintechLedgerKit.bondPrice(1000.0, 0.05, 0.05, 5, 2), 1e-6);
        assertEquals(10.4506, FintechLedgerKit.blackScholesCall(100, 100, 1, 0.05, 0.2), 1e-3);
        assertEquals(new BigDecimal("500"), FintechLedgerKit.prorateSalary(new BigDecimal("1000"), 30, 15, 0));
        assertEquals(2.0, FintechLedgerKit.analyzeFinancialRatios(
                new com.msp.fin.finratio.FinancialRatioAnalyzer.Statements(200, 100, 0, 100, 100, 10)).currentRatio(), 1e-9);
    }
}
