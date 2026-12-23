# 💳 starter-fintech-ledger

> **Fintech, Settlement, Currency, Accounting & Tax Starter Bundle — Double-Entry Ledger, Penny-Exact Money Allocator, Korean VAT Calculator, ISO 13616 IBAN / ISO 9362 BIC Validator, and FIFO Point/Mileage Ledger**

Zero-dependency Java 21 domain starter aggregating 15 single-purpose fintech, FX, accounting, Korean tax & financial modeling modules behind the unified `FintechLedgerKit` facade.

## Included Modules (Batch 1 + Batch 2 + Batch 3)
- `skill-fin-double-entry-ledger-core` — Double-entry accounting ledger enforcing `sum(debits) == sum(credits)`, 5 account types (`ASSET`, `LIABILITY`, `EQUITY`, `REVENUE`, `EXPENSE`), balances, Trial Balance, and accounting equation verification
- `skill-fin-money-allocator-pennies` — Penny-exact money allocator splitting minor-unit `long` or `BigDecimal` amounts evenly or by arbitrary ratio weights (Largest Remainder Method)
- `skill-fin-vat-tax-kr-inclusive-calc` — Korean VAT (10%) supply-price & tax-amount forward/reverse calculator with `FLOOR`, `HALF_UP`, and `BANKERS` rounding modes
- `skill-fin-iban-bic-swift-validator` — ISO 13616 IBAN validator (country length table, MOD 97-10 checksum, electronic/print formatting) & ISO 9362 BIC/SWIFT 8/11-char validator
- `skill-fin-point-mileage-fifo-ledger` — FIFO (earliest-expiring-first) point & mileage ledger with lot expiration tracking, deduction allocations, overdue expiration, and expiring-soon balance queries
- `skill-fin-iso4217-currency-registry` — ISO 4217 currency registry (KRW/USD/EUR/JPY/GBP/CNY/CHF/AUD/CAD/SGD/HKD/VND/THB/TWD/INR/BRL/MXN/KWD/BHD/JOD + custom registration like BTC) with numeric codes, 0/2/3/8 minor units, and formatting
- `skill-fin-fx-triangulation-converter` — FX rate table & pivot-currency triangulation converter (`KRW -> USD -> EUR`), inverse rate calculation, configurable bid/ask spread (bps), and `BigDecimal` rounding
- `skill-fin-kr-withholding-tax-calc` — Korean withholding tax calculator for 3.3% business income, 8.8% other income (60% expense deduction + optional 50,000 KRW small-amount exemption), 15.4% interest/dividend, and 10-won truncation (`원단위 절사`)
- `skill-fin-kr-income-tax-bracket-calc` — Korean progressive comprehensive income tax 8-bracket calculator (6% ~ 45%) with progressive deductions, 10% local income tax, marginal/effective rates, and custom bracket schedules
- `skill-fin-kr-social-insurance-calc` — Korean 4대보험 payroll deduction calculator (National Pension with min/max monthly cap, Health, Long-Term Care, Employment Insurance) returning employee & employer shares with 10-won truncation
- `skill-fin-kr-severance-pay-calc` — Korean statutory severance pay calculator (3-month average daily wage + 3/12 prorated annual bonus & unused leave allowance, ordinary daily wage floor protection, 365-day eligibility check)
- `skill-fin-compound-interest-calc` — Simple interest, discrete & continuous compound interest (`DAILY`/`WEEKLY`/`MONTHLY`/`QUARTERLY`/`SEMIANNUAL`/`ANNUAL`/`CONTINUOUS`), Effective Annual Rate (EAR), and periodic-contribution future value calculator
- `skill-fin-loan-amortization-schedule` — Period-by-period `BigDecimal` loan amortization schedule generator for `EQUAL_INSTALLMENT` (원리금균등), `EQUAL_PRINCIPAL` (원금균등), and `BULLET` (만기일시) with exact final-installment penny adjustment
- `skill-fin-npv-irr-xirr-cashflow` — Cash flow analyzer for NPV, XNPV, periodic IRR, dated XIRR (Newton-Raphson + bisection fallback), MIRR, and Payback Period
- `skill-fin-tiered-pricing-calculator` — SaaS tiered pricing calculator supporting `GRADUATED` (누진), `VOLUME` (전체 볼륨 단가), and `STAIR_STEP` (구간 정액) billing models with `BigDecimal` line-item breakdown

## Gradle Dependency
```groovy
dependencies {
    implementation 'com.msp:starter-fintech-ledger:2.0.0'
}
```

### JitPack
```groovy
repositories {
    maven { url 'https://jitpack.io' }
}

dependencies {
    implementation 'com.github.rlaguswls13.multi-skill-plugin:starter-fintech-ledger:2.0.0'
}
```

## Quick Start (`FintechLedgerKit`)
```java
import com.msp.fin.krvat.KrVatRoundingMode;
import com.msp.fin.krvat.VatBreakdown;
import com.msp.fin.ledger.Account;
import com.msp.fin.ledger.AccountType;
import com.msp.fin.ledger.DoubleEntryLedger;
import com.msp.fin.pointfifo.PointFifoLedger;
import com.msp.starter.fintech.FintechLedgerKit;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

// 1. Korean VAT (10%) Reverse Calculation (Tax-Inclusive 10,000 KRW)
VatBreakdown vat = FintechLedgerKit.krVatFromInclusive(10_000L, KrVatRoundingMode.HALF_UP);
// supplyPrice=9091, vatAmount=909, totalAmount=10000

// 2. Penny-Exact Money Allocation (85:15 Seller vs Platform Split)
long[] split = FintechLedgerKit.allocateByRatios(vat.supplyPrice(), 85, 15);
// sum(split) == 9091 (zero penny loss)

// 3. Double-Entry Accounting Ledger & Trial Balance
DoubleEntryLedger ledger = FintechLedgerKit.newLedger();
ledger.registerAccount(new Account("1010", "Cash", AccountType.ASSET, "KRW"));
ledger.registerAccount(new Account("2110", "VAT Payable", AccountType.LIABILITY, "KRW"));
ledger.registerAccount(new Account("2150", "Seller Payable", AccountType.LIABILITY, "KRW"));
ledger.registerAccount(new Account("4010", "Platform Fee", AccountType.REVENUE, "KRW"));

ledger.post(FintechLedgerKit.journalEntry(
        "JE-1001", Instant.now(), "Order settlement", "KRW",
        List.of(
                FintechLedgerKit.debit("1010", 10_000L),
                FintechLedgerKit.credit("2150", split[0]),
                FintechLedgerKit.credit("4010", split[1]),
                FintechLedgerKit.credit("2110", vat.vatAmount())
        )));
boolean balanced = ledger.trialBalance("KRW").balanced(); // true

// 4. ISO 13616 IBAN & ISO 9362 BIC/SWIFT Validation
boolean validIban = FintechLedgerKit.isValidIban("DE89 3704 0044 0532 0130 00"); // true
String printIban = FintechLedgerKit.formatIbanPrint("de89370400440532013000");
String bic11 = FintechLedgerKit.toBic11("KOEXKRSE"); // "KOEXKRSEXXX"

// 5. FIFO Point/Mileage Ledger (Earliest-Expiring-First)
PointFifoLedger points = FintechLedgerKit.newPointLedger();
points.earn("LOT-1", 1000, LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31), "Annual");
points.earn("LOT-2", 500, LocalDate.of(2026, 1, 10), LocalDate.of(2026, 3, 31), "Promo");
var deduction = points.deduct("TX-1", 700, LocalDate.of(2026, 2, 1)); // consumes LOT-2 (500) + LOT-1 (200)

// --- Batch 2 Skills ---

// 6. ISO 4217 Currency Registry & Formatting
String krwFormatted = FintechLedgerKit.formatMinorCurrency("KRW", 1_250_000L); // "₩1,250,000"
String usdFormatted = FintechLedgerKit.formatMinorCurrency("USD", 12_345L);    // "$123.45"

// 7. FX Triangulation Converter (KRW -> USD -> EUR) with Bid/Ask Spread (bps)
var fx = FintechLedgerKit.newFxConverter("USD")
        .registerRate("USD", "KRW", new java.math.BigDecimal("1400.00"), 20)
        .registerRate("USD", "EUR", new java.math.BigDecimal("0.92"), 20);
var eurResult = fx.convert(new java.math.BigDecimal("1400000"), "KRW", "EUR", 2);
// convertedAmount=920.00, route=[KRW, USD, EUR]

// 8. Korean Withholding Tax (3.3% / 8.8% / 15.4%, 10-won truncation)
var whtBiz = FintechLedgerKit.krWithholdingBusiness3_3(1_000_000L); // tax=33,000, net=967,000
var whtOther = FintechLedgerKit.krWithholdingOther8_8(1_000_000L);  // tax=88,000, net=912,000
var whtDiv = FintechLedgerKit.krWithholdingInterestDividend15_4(1_000_000L); // tax=154,000

// 9. Korean Comprehensive Income Tax (8 Progressive Brackets 6% ~ 45%)
var incomeTax = FintechLedgerKit.krComprehensiveIncomeTax(80_000_000L);
// national=13,440,000, local=1,344,000, total=14,784,000, marginalRate=0.24

// 10. Korean 4대보험 Social Insurance Payroll Calculator
var socialIns = FintechLedgerKit.krSocialInsurance(4_000_000L);
// employee=376,160, employer=386,160, netAfterInsurance=3,623,840

// --- Batch 3 Skills ---

// 11. Korean Statutory Severance Pay Calculator
var severance = FintechLedgerKit.krSeverancePay(
        LocalDate.of(2025, 1, 1), LocalDate.of(2026, 1, 1),
        9_200_000L, 0L, 0L, 0L);
// eligible=true, employmentDays=365, severancePay=3,000,000 KRW

// 12. Compound Interest & Effective Annual Rate (EAR)
var compound = FintechLedgerKit.compoundInterest(
        new java.math.BigDecimal("10000.00"), new java.math.BigDecimal("0.06"),
        new java.math.BigDecimal("5"), com.msp.fin.interest.CompoundingFrequency.MONTHLY, 2);
// futureValue=13488.50, totalInterest=3488.50

// 13. Loan Amortization Schedule (Equal Installment / Equal Principal / Bullet)
var loan = FintechLedgerKit.loanAmortizationSchedule(
        new java.math.BigDecimal("10000000"), new java.math.BigDecimal("0.06"),
        12, com.msp.fin.amortization.RepaymentMethod.EQUAL_INSTALLMENT, 0, LocalDate.of(2026, 1, 25));
// 12 periods, final endingBalance == 0

// 14. NPV / IRR / XIRR Cash Flow Analysis
var irr = FintechLedgerKit.irr(List.of(
        new java.math.BigDecimal("-1000"), new java.math.BigDecimal("400"),
        new java.math.BigDecimal("400"), new java.math.BigDecimal("400")), 6);
// irr=0.097010 (9.7010%)

// 15. Tiered SaaS Pricing Calculator (Graduated / Volume / Stair-Step)
var quote = FintechLedgerKit.calculateTieredPricing(
        com.msp.fin.tieredpricing.PricingModel.GRADUATED,
        650,
        List.of(
                com.msp.fin.tieredpricing.PricingTier.of(1, 100L, "10.00"),
                com.msp.fin.tieredpricing.PricingTier.of(101, 500L, "8.00"),
                com.msp.fin.tieredpricing.PricingTier.unbounded(501, "5.00")
        ));
// totalAmount=4950.00 across 3 tier line items
```

## Standalone JAR Extraction Guide
Each skill can also be built and dropped into any Java 21 project as a standalone zero-dependency `.jar`:
```powershell
.\gradlew.bat :modules:skill-fin-double-entry-ledger-core:jar
.\gradlew.bat :modules:skill-fin-money-allocator-pennies:jar
.\gradlew.bat :modules:skill-fin-vat-tax-kr-inclusive-calc:jar
.\gradlew.bat :modules:skill-fin-iban-bic-swift-validator:jar
.\gradlew.bat :modules:skill-fin-point-mileage-fifo-ledger:jar
.\gradlew.bat :modules:skill-fin-iso4217-currency-registry:jar
.\gradlew.bat :modules:skill-fin-fx-triangulation-converter:jar
.\gradlew.bat :modules:skill-fin-kr-withholding-tax-calc:jar
.\gradlew.bat :modules:skill-fin-kr-income-tax-bracket-calc:jar
.\gradlew.bat :modules:skill-fin-kr-social-insurance-calc:jar
.\gradlew.bat :modules:skill-fin-kr-severance-pay-calc:jar
.\gradlew.bat :modules:skill-fin-compound-interest-calc:jar
.\gradlew.bat :modules:skill-fin-loan-amortization-schedule:jar
.\gradlew.bat :modules:skill-fin-npv-irr-xirr-cashflow:jar
.\gradlew.bat :modules:skill-fin-tiered-pricing-calculator:jar
```
Built JAR artifacts are placed under `modules/<skill-name>/build/libs/<skill-name>-2.0.0.jar`.

---

## Batch 4 Expansion (20 Modules Total)

| # | Module | Key Class | Capability |
|---|---|---|---|
| 16 | `skill-fin-coupon-discount-stack-engine` | `CouponDiscountStackEngine` | Stackable vs exclusive coupon engine with caps & priority ordering |
| 17 | `skill-fin-escrow-hold-capture-fsm` | `EscrowHoldCaptureFsm` | Payment escrow FSM (hold, partial capture, release, refund invariants) |
| 18 | `skill-fin-settlement-reconciler-3way` | `ThreeWaySettlementReconciler` | 3-way settlement matcher across Order Ledger, PG, and Bank statements |
| 19 | `skill-fin-fee-commission-splitter` | `FeeCommissionSplitter` | Penny-conserving platform/PG/VAT fee & seller payout splitter |
| 20 | `skill-fin-kr-bank-code-registry` | `KoreanBankCodeRegistry` | Official Korean KFTC 3-digit bank code & SWIFT/BIC registry |


---

## Batch 5 확장 모듈 (+5개 → 총 25모듈 통합)

| # | 모듈명 | 핵심 클래스 | 주요 기능 |
| :---: | --- | --- | --- |
| 21 | `skill-fin-credit-card-bin-classifier` | `CardBinClassifier` | 신용카드 BIN/IIN 네트워크 분류 및 Luhn 검증기 |
| 22 | `skill-fin-rounding-bankers-policy` | `BankersRoundingPolicy` | 금융 통화 반올림(HALF_EVEN/HALF_UP) 및 잔여 차액 배분기 |
| 23 | `skill-fin-invoice-number-sequencer` | `InvoiceNumberSequencer` | 월별 리셋·프리픽스·체크디지트 인보이스 채번기 |
| 24 | `skill-fin-subscription-mrr-arr-calc` | `SubscriptionMrrArrCalc` | SaaS 구독 MRR/ARR/NDR 지표 계산기 |
| 25 | `skill-fin-depreciation-asset-calc` | `AssetDepreciationCalc` | 고정자산 감가상각(정액/이중체감/연수합계법) 스케줄러 |


## Batch 6 추가 모듈 (총 30개 모듈)
- `skill-fin-fifo-lifo-avg-inventory`: FIFO/LIFO/이동평균법 재고 원가(COGS)·기말재고 평가 엔진 (`FintechLedgerKit.newInventoryCosting()`)
- `skill-fin-order-book-matching-lite`: 가격-시간 우선순위 지정가 호가창 매칭 엔진 (`FintechLedgerKit.newOrderBook()`)
- `skill-fin-ohlcv-candlestick-builder`: 틱 스트림 기반 OHLCV 캔들스틱 집계 빌더 (`FintechLedgerKit.newOhlcvBuilder()`)
- `skill-fin-technical-indicators-ta`: SMA, EMA, Wilder RSI, 볼린저 밴드 기술적 지표 (`FintechLedgerKit.sma()`, `rsi()`)
- `skill-fin-vwap-twap-execution-calc`: VWAP/TWAP 및 체결 슬리피지(bps) 계산기 (`FintechLedgerKit.vwap()`)

## Batch 7 Expansion (Modules #31–#35)
- `skill-fin-portfolio-sharpe-drawdown`: `FintechLedgerKit.analyzePortfolio(...)` — 포트폴리오 누적수익률·샤프지수·최대낙폭(MDD) 분석기
- `skill-fin-var-historical-parametric`: `FintechLedgerKit.computeVar(...)` — Historical/Parametric VaR(95%/99%) 및 CVaR 계산기
- `skill-fin-aml-velocity-rule-checker`: `FintechLedgerKit.evaluateAml(...)` — 자금세탁방지(AML) 분할송금·고액거래 규칙 탐지기
- `skill-fin-fraud-velocity-risk-scorer`: `FintechLedgerKit.newFraudRiskScorer(window)` — IP·카드·디바이스 결제 이상거래(FDS) 리스크 스코어러
- `skill-fin-chargeback-dispute-tracker`: `FintechLedgerKit.newChargebackTracker(clock)` — 차지백/분쟁 기한 관리 및 증빙 상태 머신


## Batch 8 Expansion (Modules #36–#40)
- `skill-fin-dunning-retry-scheduler`: `FintechLedgerKit.standardDunningScheduler()` — 결제 실패 구독 자동 재결제(Dunning) 스케줄러
- `skill-fin-tax-nexus-rate-resolver`: `FintechLedgerKit.newTaxNexusResolver()` — 국가/주/품목별 부가세·판매세율 룰 해석기
- `skill-fin-kr-cash-receipt-validator`: `FintechLedgerKit.validateKoreanCashReceipt(...)` — 한국 현금영수증 식별번호(휴대폰/사업자/카드) 검증기
- `skill-fin-kr-resident-corp-reg-check`: `FintechLedgerKit.isValidKoreanCorpRegNumber(...)` — 한국 법인등록번호(13자리) 체크디지트 검증기
- `skill-fin-currency-word-korean-check`: `FintechLedgerKit.toKoreanCheckAmount(...)` — 수표/계약서용 한글 금액 표기(`일금 일백이십만원정`) 변환기

## Batch 9 Expansion (Modules #41–#45)
- `skill-fin-balance-sheet-trial-check`: `FintechLedgerKit.verifyTrialBalance(lines)` — 계정별 시산표 차변/대변 대차평형 검증기
- `skill-fin-journal-entry-template`: `FintechLedgerKit.saleJournalWithVat(...)` — 매출/환불/PG정산 표준 복식부기 분개 템플릿 생성기
- `skill-fin-split-bill-debt-simplifier`: `FintechLedgerKit.simplifyGroupDebts(balances)` — 그룹 더치페이 최소 이체 횟수 채무 단순화 솔버
- `skill-fin-usage-meter-aggregator`: `FintechLedgerKit.newUsageMeterAggregator()` — API/스토리지 종량제 사용량 집계 및 누진 티어 과금기
- `skill-fin-prepaid-wallet-balance-guard`: `FintechLedgerKit.newPrepaidWallet(balance)` — 음수 방지 선불 지갑 Hold/Capture/Release 잔액 가드

## Batch 10 Expansion (Modules #46–#50 — 50 Modules Complete)
- `skill-fin-giftcard-voucher-code-gen`: `FintechLedgerKit.generateVoucherCode(prefix, len, rng)` — 체크섬 포함 기프트카드/바우처 코드 생성·검증기
- `skill-fin-bond-yield-price-calc`: `FintechLedgerKit.bondPrice(...)` — 채권 가격·만기수익률(YTM)·Macaulay 듀레이션 계산기
- `skill-fin-option-black-scholes-calc`: `FintechLedgerKit.blackScholesCall(...)` — 순수 Java Black-Scholes 유럽형 옵션 가격·델타 계산기
- `skill-fin-payroll-prorated-salary`: `FintechLedgerKit.prorateSalary(...)` — 중도 입/퇴사 일할 계산 급여 산출기
- `skill-fin-financial-ratio-analyzer`: `FintechLedgerKit.analyzeFinancialRatios(statements)` — 유동비율/부채비율/ROE/순이익률 재무비율 분석기
