package com.msp.math.rational;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.RoundingMode;

import static org.junit.jupiter.api.Assertions.*;

class RationalTest {

    @Test
    void autoReducesByGcdAndNormalizesSign() {
        Rational r1 = Rational.of(6, 8);
        assertEquals(BigInteger.valueOf(3), r1.numerator());
        assertEquals(BigInteger.valueOf(4), r1.denominator());
        assertEquals("3/4", r1.toString());

        Rational r2 = Rational.of(3, -4);
        assertEquals(BigInteger.valueOf(-3), r2.numerator());
        assertEquals(BigInteger.valueOf(4), r2.denominator());
        assertEquals("-3/4", r2.toString());

        Rational r3 = Rational.of(-12, -16);
        assertEquals(r1, r3);

        Rational zero = Rational.of(0, -99);
        assertEquals(Rational.ZERO, zero);
        assertEquals(BigInteger.ONE, zero.denominator());
        assertEquals("0", zero.toString());
    }

    @Test
    void performsExactArithmeticWithoutFloatingPointDrift() {
        Rational oneThird = Rational.of(1, 3);
        Rational oneSixth = Rational.of(1, 6);

        assertEquals(Rational.of(1, 2), oneThird.add(oneSixth));
        assertEquals(Rational.of(1, 6), oneThird.subtract(oneSixth));
        assertEquals(Rational.of(1, 18), oneThird.multiply(oneSixth));
        assertEquals(Rational.of(2, 1), oneThird.divide(oneSixth));
        assertEquals(Rational.of(3, 1), oneThird.reciprocal());
        assertEquals(Rational.of(1, 9), oneThird.pow(2));
        assertEquals(Rational.of(9, 1), oneThird.pow(-2));
        assertEquals(Rational.ONE, oneThird.pow(0));
    }

    @Test
    void supportsArbitraryPrecisionBigIntegers() {
        BigInteger hugeA = new BigInteger("1000000000000000000000000000000"); // 10^30
        BigInteger hugeB = new BigInteger("3000000000000000000000000000000"); // 3 * 10^30
        Rational reduced = Rational.of(hugeA, hugeB);

        assertEquals(Rational.of(1, 3), reduced);
        assertEquals(Rational.ONE, reduced.add(reduced).add(reduced));
    }

    @Test
    void comparesAndOrdersAccurately() {
        Rational a = Rational.of(2, 3);
        Rational b = Rational.of(3, 5);
        Rational c = Rational.of(-1, 2);

        assertTrue(a.compareTo(b) > 0);
        assertTrue(b.compareTo(a) < 0);
        assertTrue(c.compareTo(Rational.ZERO) < 0);
        assertEquals(0, Rational.of(4, 6).compareTo(a));
        assertEquals(Rational.of(4, 6).hashCode(), a.hashCode());
    }

    @Test
    void convertsToBigDecimalWithSpecifiedScaleAndRounding() {
        Rational oneThird = Rational.of(1, 3);
        Rational twoThirds = Rational.of(2, 3);

        assertEquals(new BigDecimal("0.333333"), oneThird.toBigDecimal(6, RoundingMode.HALF_UP));
        assertEquals(new BigDecimal("0.666667"), twoThirds.toBigDecimal(6, RoundingMode.HALF_UP));
        assertEquals(new BigDecimal("0.666666"), twoThirds.toBigDecimal(6, RoundingMode.DOWN));
    }

    @Test
    void parsesFractionsAndIntegersAndRejectsMalformedStrings() {
        assertEquals(Rational.of(3, 4), Rational.parse("3/4"));
        assertEquals(Rational.of(-3, 4), Rational.parse(" -6 / 8 "));
        assertEquals(Rational.of(-3, 4), Rational.parse("+3/-4"));
        assertEquals(Rational.of(42), Rational.parse("42"));
        assertEquals(Rational.of(-7), Rational.parse(" -7 "));

        assertThrows(IllegalArgumentException.class, () -> Rational.parse(null));
        assertThrows(IllegalArgumentException.class, () -> Rational.parse("  "));
        assertThrows(IllegalArgumentException.class, () -> Rational.parse("1/2/3"));
        assertThrows(IllegalArgumentException.class, () -> Rational.parse("3/"));
        assertThrows(IllegalArgumentException.class, () -> Rational.parse("abc"));
        assertThrows(ArithmeticException.class, () -> Rational.parse("5/0"));
    }

    @Test
    void rejectsZeroDenominatorAndDivisionByZero() {
        assertThrows(ArithmeticException.class, () -> Rational.of(1, 0));
        assertThrows(ArithmeticException.class, () -> Rational.ONE.divide(Rational.ZERO));
        assertThrows(ArithmeticException.class, Rational.ZERO::reciprocal);
        assertThrows(ArithmeticException.class, () -> Rational.ZERO.pow(-1));
    }
}
