package com.msp.fin.iban;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class IbanBicValidatorTest {

    @Test
    void validatesWellKnownOfficialIbansAndExtractsParts() {
        IbanValidationResult de = IbanValidator.validate("DE89 3704 0044 0532 0130 00");
        assertTrue(de.valid());
        assertEquals("DE89370400440532013000", de.normalizedIban());
        assertEquals("DE", de.countryCode());
        assertEquals("89", de.checkDigits());
        assertEquals("370400440532013000", de.bban());

        assertTrue(IbanValidator.isValid("GB29 NWBK 6016 1331 9268 19"));
        assertTrue(IbanValidator.isValid("FR76 3000 6000 0112 3456 7890 189"));
        assertTrue(IbanValidator.isValid("NL91 ABNA 0417 1643 00"));
        assertTrue(IbanValidator.isValid("ES91 2100 0418 4502 0005 1332"));
    }

    @Test
    void formatsElectronicAndPrintRepresentations() {
        String raw = "de89-3704-0044-0532-0130-00";
        assertEquals("DE89370400440532013000", IbanValidator.formatElectronic(raw));
        assertEquals("DE89 3704 0044 0532 0130 00", IbanValidator.formatPrint(raw));
    }

    @Test
    void rejectsTamperedChecksumWrongLengthAndUnknownCountry() {
        IbanValidationResult badChecksum = IbanValidator.validate("DE89 3704 0044 0532 0130 01");
        assertFalse(badChecksum.valid());
        assertTrue(badChecksum.errorReason().contains("MOD 97-10"));

        IbanValidationResult badLength = IbanValidator.validate("DE893704004405320130");
        assertFalse(badLength.valid());
        assertTrue(badLength.errorReason().contains("Invalid length"));

        IbanValidationResult unknownCountry = IbanValidator.validate("ZZ99370400440532013000");
        assertFalse(unknownCountry.valid());
        assertTrue(unknownCountry.errorReason().contains("Unsupported"));

        assertThrows(IllegalArgumentException.class, () -> IbanValidator.formatPrint("INVALID"));
    }

    @Test
    void validatesEightAndElevenCharacterBicSwiftCodes() {
        BicValidationResult bic8 = BicSwiftValidator.validate("koexkrse");
        assertTrue(bic8.valid());
        assertEquals("KOEXKRSE", bic8.normalizedBic());
        assertEquals("KOEX", bic8.bankCode());
        assertEquals("KR", bic8.countryCode());
        assertEquals("SE", bic8.locationCode());
        assertEquals("XXX", bic8.branchCode());
        assertEquals("KOEXKRSEXXX", BicSwiftValidator.toBic11("koexkrse"));

        BicValidationResult bic11 = BicSwiftValidator.validate("DEUTDEFF500");
        assertTrue(bic11.valid());
        assertEquals("500", bic11.branchCode());
        assertEquals("DEUTDEFF500", BicSwiftValidator.toBic11("DEUTDEFF500"));
    }

    @Test
    void rejectsInvalidBicSwiftCodes() {
        assertFalse(BicSwiftValidator.isValid(null));
        assertFalse(BicSwiftValidator.isValid("   "));
        assertFalse(BicSwiftValidator.isValid("DEUTDE"));       // 6 chars
        assertFalse(BicSwiftValidator.isValid("DEUTDEFF50"));   // 10 chars
        assertFalse(BicSwiftValidator.isValid("1234DEFF"));     // numeric bank code
        assertFalse(BicSwiftValidator.isValid("DEUT12FF"));     // numeric country code
        assertThrows(IllegalArgumentException.class, () -> BicSwiftValidator.toBic11("BAD"));
    }
}
