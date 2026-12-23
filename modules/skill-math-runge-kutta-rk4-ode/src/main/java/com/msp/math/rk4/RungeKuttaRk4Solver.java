package com.msp.math.rk4;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.function.BiFunction;
import java.util.function.DoubleBinaryOperator;

/**
 * Classical 4th-order Runge-Kutta (RK4) numerical ODE solver for scalar and coupled vector systems.
 */
public final class RungeKuttaRk4Solver {

    public record State(double t, double[] y) {
        public State {
            y = Arrays.copyOf(y, y.length);
        }

        @Override
        public double[] y() {
            return Arrays.copyOf(y, y.length);
        }
    }

    private RungeKuttaRk4Solver() {
    }

    public static double solveScalarFinal(
            DoubleBinaryOperator dydt, double t0, double y0, double tEnd, int steps) {
        Objects.requireNonNull(dydt, "dydt must not be null");
        if (steps < 1) {
            throw new IllegalArgumentException("steps must be >= 1");
        }
        double h = (tEnd - t0) / steps;
        double t = t0;
        double y = y0;
        for (int i = 0; i < steps; i++) {
            double k1 = dydt.applyAsDouble(t, y);
            double k2 = dydt.applyAsDouble(t + 0.5 * h, y + 0.5 * h * k1);
            double k3 = dydt.applyAsDouble(t + 0.5 * h, y + 0.5 * h * k2);
            double k4 = dydt.applyAsDouble(t + h, y + h * k3);
            y += (h / 6.0) * (k1 + 2.0 * k2 + 2.0 * k3 + k4);
            t += h;
        }
        return y;
    }

    public static List<State> solveSystem(
            BiFunction<Double, double[], double[]> derivative,
            double t0, double[] y0, double tEnd, int steps) {
        Objects.requireNonNull(derivative, "derivative must not be null");
        Objects.requireNonNull(y0, "y0 must not be null");
        if (steps < 1 || y0.length == 0) {
            throw new IllegalArgumentException("steps must be >= 1 and y0 non-empty");
        }
        int n = y0.length;
        double h = (tEnd - t0) / steps;
        double t = t0;
        double[] y = Arrays.copyOf(y0, n);
        List<State> trajectory = new ArrayList<>(steps + 1);
        trajectory.add(new State(t, y));

        for (int i = 0; i < steps; i++) {
            double[] k1 = derivative.apply(t, y);
            double[] y2 = addScaled(y, k1, 0.5 * h);
            double[] k2 = derivative.apply(t + 0.5 * h, y2);
            double[] y3 = addScaled(y, k2, 0.5 * h);
            double[] k3 = derivative.apply(t + 0.5 * h, y3);
            double[] y4 = addScaled(y, k3, h);
            double[] k4 = derivative.apply(t + h, y4);

            double[] next = new double[n];
            for (int j = 0; j < n; j++) {
                next[j] = y[j] + (h / 6.0) * (k1[j] + 2.0 * k2[j] + 2.0 * k3[j] + k4[j]);
            }
            y = next;
            t += h;
            trajectory.add(new State(t, y));
        }
        return List.copyOf(trajectory);
    }

    private static double[] addScaled(double[] base, double[] delta, double scale) {
        double[] out = new double[base.length];
        for (int i = 0; i < base.length; i++) {
            out[i] = base[i] + scale * delta[i];
        }
        return out;
    }
}
