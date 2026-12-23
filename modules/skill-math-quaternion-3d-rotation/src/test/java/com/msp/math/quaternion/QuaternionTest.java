package com.msp.math.quaternion;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class QuaternionTest {

    @Test
    void rotatesVector90DegreesAroundZAxis() {
        Quaternion q = Quaternion.fromAxisAngle(0, 0, 1, Math.PI / 2.0);
        double[] rotated = q.rotateVector(1, 0, 0);
        assertArrayEquals(new double[]{0.0, 1.0, 0.0}, rotated, 1e-12);
    }

    @Test
    void slerpInterpolatesHalfwayRotation() {
        Quaternion start = Quaternion.identity();
        Quaternion end = Quaternion.fromAxisAngle(0, 0, 1, Math.PI / 2.0);
        Quaternion mid = Quaternion.slerp(start, end, 0.5);
        double[] rotated = mid.rotateVector(1, 0, 0);
        double invSqrt2 = Math.sqrt(0.5);
        assertArrayEquals(new double[]{invSqrt2, invSqrt2, 0.0}, rotated, 1e-12);
    }

    @Test
    void composesRotationsAndRejectsZeroAxis() {
        Quaternion r1 = Quaternion.fromAxisAngle(0, 0, 1, Math.PI / 2.0);
        Quaternion r2 = r1.multiply(r1);
        assertArrayEquals(new double[]{-1.0, 0.0, 0.0}, r2.rotateVector(1, 0, 0), 1e-12);
        assertThrows(IllegalArgumentException.class, () -> Quaternion.fromAxisAngle(0, 0, 0, 1.0));
    }
}
