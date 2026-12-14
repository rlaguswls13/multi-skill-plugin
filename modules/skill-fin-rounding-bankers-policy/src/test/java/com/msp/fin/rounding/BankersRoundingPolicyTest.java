package com.msp.fin.rounding;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class BankersRoundingPolicyTest {

    @Test
    void roundsTiesToEvenInBankersMode() {
        var usd = BankersRoundingPolicy.usdBankers();
        assertEquals(new BigDecimal("2.34"), usd.round(new BigDecimal("2.345")));
        assertEquals(new BigDecimal("2.36"), usd.round(new BigDecimal("2.355")));
    }

    @Test
    void allocatesPennyRemaindersWithExactReconciliation() {
        var usd = BankersRoundingPolicy.usdBankers();
        var shares = usd.allocateProportionally(new BigDecimal("100.00"),
                List.of(BigDecimal.ONE, BigDecimal.ONE, BigDecimal.ONE));
        assertEquals(List.of(new BigDecimal("33.34"), new BigDecimal("33.33"), new BigDecimal("33.33")), shares);
        BigDecimal sum = shares.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        assertEquals(new BigDecimal("100.00"), sum);
    }

    @Test
    void supportsZeroScaleKrwPolicy() {
        var krw = BankersRoundingPolicy.krwHalfUp();
        assertEquals(new BigDecimal("1001"), krw.round(new BigDecimal("1000.5")));
    }
}
