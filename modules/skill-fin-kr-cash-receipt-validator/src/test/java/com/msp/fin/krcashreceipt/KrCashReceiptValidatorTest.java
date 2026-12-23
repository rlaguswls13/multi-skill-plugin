package com.msp.fin.krcashreceipt;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class KrCashReceiptValidatorTest {

    @Test
    void validatesKoreanMobilePhoneAndBusinessNumber() {
        var phone = KrCashReceiptValidator.validate("010-1234-5678");
        assertTrue(phone.valid());
        assertEquals(KrCashReceiptValidator.IdentifierType.MOBILE_PHONE, phone.type());

        var biz = KrCashReceiptValidator.validate("120-81-47521");
        assertTrue(biz.valid());
        assertEquals(KrCashReceiptValidator.IdentifierType.BUSINESS_REG_NUMBER, biz.type());
    }

    @Test
    void validatesCashReceiptCard() {
        var card = KrCashReceiptValidator.validate("1544-2020-1234-5678-90");
        assertTrue(card.valid());
        assertEquals(KrCashReceiptValidator.IdentifierType.CASH_RECEIPT_CARD, card.type());
    }

    @Test
    void rejectsInvalidChecksumOrUnknownFormat() {
        assertFalse(KrCashReceiptValidator.validate("120-81-47529").valid());
        assertFalse(KrCashReceiptValidator.validate("abc").valid());
    }
}
