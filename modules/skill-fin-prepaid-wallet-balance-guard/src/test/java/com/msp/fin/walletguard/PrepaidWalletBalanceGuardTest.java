package com.msp.fin.walletguard;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

class PrepaidWalletBalanceGuardTest {

    @Test
    void holdsAndCapturesBalanceSafely() {
        var wallet = new PrepaidWalletBalanceGuard(new BigDecimal("1000"));
        assertTrue(wallet.hold("h1", new BigDecimal("400")));
        assertEquals(0, wallet.availableBalance().compareTo(new BigDecimal("600")));
        assertEquals(0, wallet.heldBalance().compareTo(new BigDecimal("400")));

        assertTrue(wallet.capture("h1"));
        assertEquals(0, wallet.totalBalance().compareTo(new BigDecimal("600")));
    }

    @Test
    void releasesHoldBackToAvailableBalance() {
        var wallet = new PrepaidWalletBalanceGuard(new BigDecimal("500"));
        assertTrue(wallet.hold("h1", new BigDecimal("300")));
        assertTrue(wallet.release("h1"));
        assertEquals(0, wallet.availableBalance().compareTo(new BigDecimal("500")));
        assertEquals(0, wallet.heldBalance().compareTo(BigDecimal.ZERO));
    }

    @Test
    void preventsOverdraftAndDuplicateHoldIds() {
        var wallet = new PrepaidWalletBalanceGuard(new BigDecimal("100"));
        assertFalse(wallet.hold("h1", new BigDecimal("150")));
        assertTrue(wallet.hold("h1", new BigDecimal("60")));
        assertFalse(wallet.hold("h1", new BigDecimal("10")));
    }
}
