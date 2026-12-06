package ru.nick.ntmphysicsplus.thermal;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Stability on harsh material contrasts: a steel block in air with a strong
 * source must stay bounded and conservative even with large time steps.
 */
class SolverStabilityTest {

    @Test
    void steelInAirWithLargeTimeStepStaysStable() {
        ThermalGrid grid = new ThermalGrid(new MaterialRegistry());
        grid.setEnvTemperature(5.0);
        grid.sleepAfterQuietSteps = 0;
        for (int x = 0; x < 8; x++) {
            for (int y = 0; y < 8; y++) {
                for (int z = 0; z < 8; z++) {
                    boolean steel = x >= 2 && x <= 5 && y >= 2 && y <= 5 && z >= 2 && z <= 5;
                    grid.addCell(x, y, z, steel ? MaterialRegistry.STEEL : MaterialRegistry.AIR);
                }
            }
        }
        ThermalSolver solver = new ThermalSolver();
        grid.setSource(3, 3, 3, 50000.0);
        grid.rebuildConductances(); // skins must exist before the baseline snapshot

        double dt = 5.0;
        int steps = 40;
        double e0 = grid.energyTotal();
        for (int i = 0; i < steps; i++) {
            solver.step(grid, dt);
        }
        double e1 = grid.energyTotal();
        double qAdded = 50000.0 * dt * steps;

        double tMax = Double.NEGATIVE_INFINITY;
        for (int x = 0; x < 8; x++) {
            for (int y = 0; y < 8; y++) {
                for (int z = 0; z < 8; z++) {
                    double t = grid.getTemperature(x, y, z);
                    assertTrue(Double.isFinite(t), "temperature must stay finite at " + x + "," + y + "," + z);
                    if (t > tMax) {
                        tMax = t;
                    }
                }
            }
        }
        assertTrue(tMax < 1000.0, "temperature must stay bounded, max = " + tMax);
        assertEquals(qAdded, e1 - e0, qAdded * 1e-6, "energy balance must hold on harsh contrasts");
    }
}
