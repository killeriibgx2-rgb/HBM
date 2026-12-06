package ru.nick.ntmphysicsplus.thermal;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Energy conservation in adiabatic boxes (all boundary conductances zero):
 * after a burn phase the total energy must stay constant to double precision.
 */
class EnergyConservationTest {

    @Test
    void adiabaticStoneBoxConservesEnergy() {
        ThermalGrid grid = new ThermalGrid(new MaterialRegistry());
        grid.setEnvTemperature(5.0);
        grid.sleepAfterQuietSteps = 0;
        for (int x = 0; x < 8; x++) {
            for (int y = 0; y < 8; y++) {
                for (int z = 0; z < 8; z++) {
                    grid.addCell(x, y, z, MaterialRegistry.STONE);
                }
            }
        }
        ThermalSolver solver = new ThermalSolver();
        grid.setSource(3, 3, 3, 2500.0);
        grid.setSource(4, 3, 3, 2500.0);
        grid.rebuildConductances();

        double dt = 2.0;
        double e0 = grid.energyTotal();
        int burnSteps = 25;
        for (int i = 0; i < burnSteps; i++) {
            solver.step(grid, dt);
        }
        double qAdded = 5000.0 * dt * burnSteps;
        double eBurn = grid.energyTotal();
        assertEquals(qAdded, eBurn - e0, qAdded * 1e-9, "burn energy must match source work");

        grid.setSource(3, 3, 3, 0.0);
        grid.setSource(4, 3, 3, 0.0);
        for (int i = 0; i < 100; i++) {
            solver.step(grid, dt);
        }
        double eEnd = grid.energyTotal();
        double drift = Math.abs(eEnd - eBurn) / Math.abs(eBurn - e0);
        assertTrue(drift < 1e-9, "adiabatic drift too large: " + drift);
    }

    @Test
    void adiabaticMixedBoxWithSkinsConservesEnergy() {
        ThermalGrid grid = new ThermalGrid(new MaterialRegistry());
        grid.setEnvTemperature(5.0);
        grid.sleepAfterQuietSteps = 0;
        for (int x = 0; x < 8; x++) {
            for (int y = 0; y < 8; y++) {
                for (int z = 0; z < 8; z++) {
                    grid.addCell(x, y, z, y < 2 ? MaterialRegistry.CONCRETE : MaterialRegistry.AIR);
                }
            }
        }
        ThermalSolver solver = new ThermalSolver();
        grid.setSource(3, 4, 3, 3000.0);
        grid.rebuildConductances();

        double dt = 2.0;
        for (int i = 0; i < 25; i++) {
            solver.step(grid, dt);
        }
        grid.setSource(3, 4, 3, 0.0);
        double eBurn = grid.energyTotal();
        for (int i = 0; i < 150; i++) {
            solver.step(grid, dt);
        }
        double drift = Math.abs(grid.energyTotal() - eBurn) / Math.abs(eBurn);
        assertTrue(drift < 1e-9, "mixed-box drift too large: " + drift);
        assertTrue(grid.hasSkin(1, 1, 1), "concrete cells next to air must have skin nodes");
    }
}
