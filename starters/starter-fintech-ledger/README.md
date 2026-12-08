# 💳 starter-fintech-ledger

> **Fintech, Settlement, Currency, Accounting & Tax Starter Bundle — Double-Entry Ledger, Penny-Exact Money Allocator, Korean VAT Calculator, ISO 13616 IBAN / ISO 9362 BIC Validator, and FIFO Point/Mileage Ledger**

Zero-dependency Java 21 domain starter aggregating 5 single-purpose fintech & accounting modules behind the unified `FintechLedgerKit` facade.

## Included Modules
- `skill-fin-double-entry-ledger-core` — Double-entry accounting ledger enforcing `sum(debits) == sum(credits)`, 5 account types (`ASSET`, `LIABILITY`, `EQUITY`, `REVENUE`, `EXPENSE`), balances, Trial Balance, and accounting equation verification
- `skill-fin-money-allocator-pennies` — Penny-exact money allocator splitting minor-unit `long` or `BigDecimal` amounts evenly or by arbitrary ratio weights (Largest Remainder Method)
- `skill-fin-vat-tax-kr-inclusive-calc` — Korean VAT (10%) supply-price & tax-amount forward/reverse calculator with `FLOOR`, `HALF_UP`, and `BANKERS` rounding modes
- `skill-fin-iban-bic-swift-validator` — ISO 13616 IBAN validator (country length table, MOD 97-10 checksum, electronic/print formatting) & ISO 9362 BIC/SWIFT 8/11-char validator
- `skill-fin-point-mileage-fifo-ledger` — FIFO (earliest-expiring-first) point & mileage ledger with lot expiration tracking, deduction allocations, overdue expiration, and expiring-soon balance queries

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
```

## Standalone JAR Extraction Guide
Each skill can also be built and dropped into any Java 21 project as a standalone zero-dependency `.jar`:
```powershell
.\gradlew.bat :modules:skill-fin-double-entry-ledger-core:jar
.\gradlew.bat :modules:skill-fin-money-allocator-pennies:jar
.\gradlew.bat :modules:skill-fin-vat-tax-kr-inclusive-calc:jar
.\gradlew.bat :modules:skill-fin-iban-bic-swift-validator:jar
.\gradlew.bat :modules:skill-fin-point-mileage-fifo-ledger:jar
```
Built JAR artifacts are placed under `modules/<skill-name>/build/libs/<skill-name>-2.0.0.jar`.
