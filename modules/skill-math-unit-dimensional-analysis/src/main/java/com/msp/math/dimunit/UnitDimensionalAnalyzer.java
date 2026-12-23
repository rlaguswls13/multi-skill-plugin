package com.msp.math.dimunit;

import java.util.Objects;

/**
 * Pure Java 21 SI dimensional analysis engine (mass, length, time exponents + scale conversion).
 */
public final class UnitDimensionalAnalyzer {

    public record Dimension(int mass, int length, int time) {
        public static final Dimension SCALAR = new Dimension(0, 0, 0);
        public static final Dimension MASS = new Dimension(1, 0, 0);
        public static final Dimension LENGTH = new Dimension(0, 1, 0);
        public static final Dimension TIME = new Dimension(0, 0, 1);
        public static final Dimension VELOCITY = new Dimension(0, 1, -1);
        public static final Dimension ACCELERATION = new Dimension(0, 1, -2);
        public static final Dimension FORCE = new Dimension(1, 1, -2);

        public Dimension multiply(Dimension other) {
            return new Dimension(mass + other.mass, length + other.length, time + other.time);
        }

        public Dimension divide(Dimension other) {
            return new Dimension(mass - other.mass, length - other.length, time - other.time);
        }
    }

    public record Quantity(double siValue, Dimension dimension) {
        public Quantity {
            Objects.requireNonNull(dimension, "dimension must not be null");
        }

        public Quantity add(Quantity other) {
            if (!dimension.equals(other.dimension)) {
                throw new IllegalArgumentException("Incompatible dimensions: " + dimension + " vs " + other.dimension);
            }
            return new Quantity(siValue + other.siValue, dimension);
        }

        public Quantity multiply(Quantity other) {
            return new Quantity(siValue * other.siValue, dimension.multiply(other.dimension));
        }

        public Quantity divide(Quantity other) {
            return new Quantity(siValue / other.siValue, dimension.divide(other.dimension));
        }
    }

    private UnitDimensionalAnalyzer() {
    }
}
