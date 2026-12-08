package com.msp.cloud.k8sqty;

import org.junit.jupiter.api.Test;

import java.math.BigInteger;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class K8sQuantityTest {

    @Test
    void parseCpuMillicoresAndWholeCores() {
        K8sQuantity halfCore = K8sQuantity.parse("500m");
        K8sQuantity twoCores = K8sQuantity.parse("2");
        K8sQuantity fractional = K8sQuantity.parse("1.5");

        assertEquals(BigInteger.valueOf(500), halfCore.toMillicores());
        assertEquals(BigInteger.valueOf(2000), twoCores.toMillicores());
        assertEquals(BigInteger.valueOf(1500), fractional.toMillicores());
        assertEquals("500m", halfCore.toCanonicalString());
        assertEquals("2", twoCores.toCanonicalString());
        assertEquals("1500m", fractional.toCanonicalString());
    }

    @Test
    void parseBinaryAndDecimalMemoryUnits() {
        K8sQuantity mi128 = K8sQuantity.parse("128Mi");
        K8sQuantity gi2 = K8sQuantity.parse("2Gi");
        K8sQuantity g1_5 = K8sQuantity.parse("1.5G");
        K8sQuantity ki1000 = K8sQuantity.parse("1000Ki");

        assertEquals(BigInteger.valueOf(128L * 1024 * 1024), mi128.toBytesExact());
        assertEquals(BigInteger.valueOf(2L * 1024 * 1024 * 1024), gi2.toBytesExact());
        assertEquals(BigInteger.valueOf(1_500_000_000L), g1_5.toBytesExact());
        assertEquals(BigInteger.valueOf(1000L * 1024), ki1000.toBytesExact());

        assertEquals("128Mi", mi128.toCanonicalString());
        assertEquals("2Gi", gi2.toCanonicalString());
        assertEquals("1500M", g1_5.toCanonicalString());
    }

    @Test
    void arithmeticSumSubtractMultiplyAndCompare() {
        K8sQuantity pod1 = K8sQuantity.parse("500m");
        K8sQuantity pod2 = K8sQuantity.parse("1500m");
        K8sQuantity totalCpu = K8sQuantity.sum(List.of(pod1, pod2));
        assertEquals(K8sQuantity.parse("2"), totalCpu);
        assertEquals("2", totalCpu.toCanonicalString());

        K8sQuantity mem1 = K8sQuantity.parse("512Mi");
        K8sQuantity mem2 = K8sQuantity.parse("512Mi");
        K8sQuantity totalMem = mem1.add(mem2);
        assertEquals(K8sQuantity.parse("1Gi"), totalMem);
        assertEquals("1Gi", totalMem.toCanonicalString());

        assertTrue(K8sQuantity.parse("1Gi").isGreaterThan(K8sQuantity.parse("1G")));
        assertEquals(K8sQuantity.parse("256Mi"), mem1.subtract(K8sQuantity.parse("256Mi")));
        assertEquals(K8sQuantity.parse("1500m"), pod1.multiply(3));
    }

    @Test
    void scientificNotationAndNegativeQuantities() {
        K8sQuantity sci = K8sQuantity.parse("1e6");
        assertEquals(BigInteger.valueOf(1_000_000L), sci.toBytesExact());
        assertEquals("1M", sci.formatDecimal());

        K8sQuantity neg = K8sQuantity.parse("-250m");
        assertTrue(neg.isNegative());
        assertEquals(BigInteger.valueOf(-250), neg.toMillicores());
        assertEquals("-250m", neg.toCanonicalString());
    }

    @Test
    void invalidQuantitiesThrowIllegalArgumentException() {
        assertThrows(IllegalArgumentException.class, () -> K8sQuantity.parse(null));
        assertThrows(IllegalArgumentException.class, () -> K8sQuantity.parse(" "));
        assertThrows(IllegalArgumentException.class, () -> K8sQuantity.parse("100K")); // K8s requires lowercase k or Ki
        assertThrows(IllegalArgumentException.class, () -> K8sQuantity.parse("128MB"));
        assertThrows(IllegalArgumentException.class, () -> K8sQuantity.parse("abc"));
        assertThrows(ArithmeticException.class, () -> K8sQuantity.parse("500m").toBytesExact());
    }
}
