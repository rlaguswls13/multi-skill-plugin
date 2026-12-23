package com.msp.math.complex;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ComplexNumberTest {

    @Test
    void performsArithmeticAndConjugate() {
        ComplexNumber a = ComplexNumber.of(3, 4);
        ComplexNumber b = ComplexNumber.of(1, -2);
        assertEquals(ComplexNumber.of(4, 2), a.add(b));
        assertEquals(ComplexNumber.of(11, -2), a.multiply(b));
        assertEquals(5.0, a.abs(), 1e-12);
        ComplexNumber q = a.multiply(b).divide(b);
        assertEquals(3.0, q.re(), 1e-12);
        assertEquals(4.0, q.im(), 1e-12);
    }

    @Test
    void verifiesEulerIdentityAndPolarConversion() {
        ComplexNumber eulerPi = ComplexNumber.euler(Math.PI).add(ComplexNumber.ONE);
        assertEquals(0.0, eulerPi.re(), 1e-12);
        assertEquals(0.0, eulerPi.im(), 1e-12);

        ComplexNumber polar = ComplexNumber.fromPolar(2.0, Math.PI / 3.0);
        assertEquals(1.0, polar.re(), 1e-12);
        assertEquals(Math.sqrt(3.0), polar.im(), 1e-12);
    }

    @Test
    void computesSqrtAndRejectsZeroDivision() {
        ComplexNumber root = ComplexNumber.of(-1, 0).sqrt();
        assertEquals(0.0, root.re(), 1e-12);
        assertEquals(1.0, root.im(), 1e-12);
        assertThrows(ArithmeticException.class, () -> ComplexNumber.ONE.divide(ComplexNumber.ZERO));
    }
}
