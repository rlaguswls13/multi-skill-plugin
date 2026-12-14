package com.msp.val.secid;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SecurityIdValidatorTest {

    @Test
    void validatesIsinCodes() {
        assertTrue(SecurityIdValidator.isValidIsin("US0378331005")); // Apple
        assertTrue(SecurityIdValidator.isValidIsin("KR7005930003")); // Samsung Electronics
        assertFalse(SecurityIdValidator.isValidIsin("US0378331006"));
        assertFalse(SecurityIdValidator.isValidIsin("120378331005"));
    }

    @Test
    void validatesCusipCodes() {
        assertTrue(SecurityIdValidator.isValidCusip("037833100")); // Apple
        assertTrue(SecurityIdValidator.isValidCusip("594918104")); // Microsoft
        assertFalse(SecurityIdValidator.isValidCusip("037833101"));
    }

    @Test
    void validatesSedolCodesAndRejectsVowels() {
        assertTrue(SecurityIdValidator.isValidSedol("0263494")); // BAE Systems
        assertTrue(SecurityIdValidator.isValidSedol("B0WNLY7"));
        assertFalse(SecurityIdValidator.isValidSedol("B0WNLY8"));
        assertFalse(SecurityIdValidator.isValidSedol("A263494")); // vowel forbidden
    }
}
