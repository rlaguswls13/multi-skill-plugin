package com.msp.crypto.timingsafe;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TimingSafeComparatorTest {

    @Test
    void comparesByteArraysInConstantTime() {
        byte[] a = {1, 2, 3, 4};
        byte[] b = {1, 2, 3, 4};
        byte[] c = {1, 2, 3, 5};
        byte[] d = {1, 2, 3};

        assertTrue(TimingSafeComparator.equals(a, b));
        assertFalse(TimingSafeComparator.equals(a, c));
        assertFalse(TimingSafeComparator.equals(a, d));
        assertTrue(TimingSafeComparator.equals((byte[]) null, (byte[]) null));
        assertFalse(TimingSafeComparator.equals(a, null));
    }

    @Test
    void comparesCharArraysInConstantTime() {
        assertTrue(TimingSafeComparator.equals("secret".toCharArray(), "secret".toCharArray()));
        assertFalse(TimingSafeComparator.equals("secret".toCharArray(), "secreT".toCharArray()));
        assertFalse(TimingSafeComparator.equals("secret".toCharArray(), "sec".toCharArray()));
    }

    @Test
    void comparesUtf8Strings() {
        assertTrue(TimingSafeComparator.equalsUtf8("토큰-1234", "토큰-1234"));
        assertFalse(TimingSafeComparator.equalsUtf8("토큰-1234", "토큰-1235"));
        assertFalse(TimingSafeComparator.equalsUtf8("a", null));
    }

    @Test
    void comparesHexCaseInsensitivelyAndRejectsInvalidHex() {
        assertTrue(TimingSafeComparator.equalsHex("deadBEEF", "DEADBEEF"));
        assertFalse(TimingSafeComparator.equalsHex("deadbeef", "deadbeee"));
        assertFalse(TimingSafeComparator.equalsHex("not-hex", "deadbeef"));
    }

    @Test
    void wipesByteAndCharArrays() {
        byte[] b = {9, 8, 7};
        char[] c = {'p', 'w', 'd'};
        TimingSafeComparator.wipe(b);
        TimingSafeComparator.wipe(c);
        assertArrayEquals(new byte[]{0, 0, 0}, b);
        assertArrayEquals(new char[]{'\0', '\0', '\0'}, c);
    }
}
