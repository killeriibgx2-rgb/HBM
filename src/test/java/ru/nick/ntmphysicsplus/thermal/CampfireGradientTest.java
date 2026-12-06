package ru.nick.ntmphysicsplus.thermal;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Spatial gradient around a campfire in a concrete room:
 * nearer the fire is hotter, the ceiling above the fire is warmer
 * than the far floor — smooth gradients, not block-sized steps.
 */
class CampfireGradientTest {

    @Test
    void gradientAroundCampfire() {
        ThermalGrid grid = new ThermalGrid(new MaterialRegistry());
        grid.setEnvTemperature(5.0);
        grid.sleepAfterQuietSteps = 0;
        // room: interior 10×4×10 air cells (5×2×5 m), 1-cell concrete walls
        for (int x = 0; x <= 11; x++) {
            for (int y = 0; y <= 5; y++) {
                for (int z = 0; z <= 11; z++) {
                    boolean inside = x >= 1 && x <= 10 && y >= 1 && y <= 4 && z >= 1 && z <= 10;
                    grid.addCell(x, y, z, inside ? MaterialRegistry.AIR : MaterialRegistry.CONCRETE);
                }
            }
        }
        ThermalSolver solver = new ThermalSolver();
        grid.setSource(5, 1, 5, 1500.0);
        grid.setSource(6, 1, 5, 1500.0);

        for (int i = 0; i < 300; i++) { // 20 min of fire at dt = 4 s
            solver.step(grid, 4.0);
        }

        double near = grid.getTemperature(7, 1, 5);       // 0.5 m from the fire
        double mid = grid.getTemperature(9, 2, 8);        // middle of the room
        double far = grid.getTemperature(10, 1, 10);      // far corner
        double ceiling = grid.getTemperature(5, 4, 5);    // above the fire
        double farFloor = grid.getTemperature(10, 1, 10); // far corner at floor level

        assertTrue(near > 40.0, "near the fire must be hot, was " + near);
        assertTrue(near > mid + 20.0, "near must beat mid by a wide margin: " + near + " vs " + mid);
        assertTrue(mid > far + 0.5, "mid must be warmer than the far corner: " + mid + " vs " + far);
        assertTrue(ceiling > 25.0, "ceiling above the fire must be warm, was " + ceiling);
        assertTrue(ceiling > farFloor + 20.0,
                "ceiling above fire must beat the far floor: " + ceiling + " vs " + farFloor);
    }
}
