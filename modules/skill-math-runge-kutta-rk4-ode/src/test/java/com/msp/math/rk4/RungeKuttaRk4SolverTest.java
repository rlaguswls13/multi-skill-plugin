package com.msp.math.rk4;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class RungeKuttaRk4SolverTest {

    @Test
    void solvesExponentialGrowthScalarOde() {
        // dy/dt = y, y(0) = 1 -> y(1) = e
        double y1 = RungeKuttaRk4Solver.solveScalarFinal((t, y) -> y, 0.0, 1.0, 1.0, 100);
        assertEquals(Math.E, y1, 1e-8);
    }

    @Test
    void solvesHarmonicOscillatorSystem() {
        // x' = v, v' = -x, x(0)=1, v(0)=0 -> x(pi) = -1, v(pi) = 0
        List<RungeKuttaRk4Solver.State> traj = RungeKuttaRk4Solver.solveSystem(
                (t, y) -> new double[]{y[1], -y[0]},
                0.0, new double[]{1.0, 0.0}, Math.PI, 200);
        assertEquals(201, traj.size());
        RungeKuttaRk4Solver.State last = traj.get(traj.size() - 1);
        assertEquals(-1.0, last.y()[0], 1e-6);
        assertEquals(0.0, last.y()[1], 1e-6);
    }

    @Test
    void rejectsInvalidStepCount() {
        assertThrows(IllegalArgumentException.class,
                () -> RungeKuttaRk4Solver.solveScalarFinal((t, y) -> y, 0, 1, 1, 0));
        assertThrows(IllegalArgumentException.class,
                () -> RungeKuttaRk4Solver.solveSystem((t, y) -> y, 0, new double[0], 1, 10));
    }
}
