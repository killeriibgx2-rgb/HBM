package ru.nick.ntmphysicsplus.thermal;

import java.util.ArrayList;
import java.util.List;

/**
 * Shared scenario builders for engine tests. Coordinates match the validated
 * reference runs (0.5 m cells, env = 5 °C).
 */
final class TestRooms {

    static final double ENV = 5.0;

    static final class Room {
        final ThermalGrid grid;
        final ThermalSolver solver;
        final List<int[]> air = new ArrayList<>();
        final List<int[]> walls = new ArrayList<>();

        Room(int wallMat) {
            grid = new ThermalGrid(new MaterialRegistry());
            grid.setEnvTemperature(ENV);
            grid.sleepAfterQuietSteps = 0; // no sleeping in physics tests
            solver = new ThermalSolver();
            // box 0..7 × 0..4 × 0..7, interior 1..6 × 1..3 × 1..6
            for (int x = 0; x <= 7; x++) {
                for (int y = 0; y <= 4; y++) {
                    for (int z = 0; z <= 7; z++) {
                        boolean inside = x >= 1 && x <= 6 && y >= 1 && y <= 3 && z >= 1 && z <= 6;
                        if (inside) {
                            grid.addCell(x, y, z, MaterialRegistry.AIR);
                            air.add(new int[]{x, y, z});
                        } else {
                            grid.addCell(x, y, z, wallMat);
                            walls.add(new int[]{x, y, z});
                        }
                    }
                }
            }
        }

        /** Adds a 1-cell soil ring with Robin boundary to env on its outer edge. */
        void soilRing(double gb) {
            for (int x = -1; x <= 8; x++) {
                for (int y = -1; y <= 5; y++) {
                    for (int z = -1; z <= 8; z++) {
                        if (grid.hasCell(x, y, z)) {
                            continue;
                        }
                        grid.addCell(x, y, z, MaterialRegistry.SOIL);
                        boolean edge = x == -1 || x == 8 || y == -1 || y == 5 || z == -1 || z == 8;
                        if (edge) {
                            grid.setBoundaryConductance(x, y, z, gb);
                        }
                    }
                }
            }
        }

        /** Ventilation: identical boundary conductance on every air cell. */
        void vent(double gPerAirCell) {
            for (int[] p : air) {
                grid.setBoundaryConductance(p[0], p[1], p[2], gPerAirCell);
            }
        }

        /** Puts the room into a well-heated state: warm air, warm skins, warm mass. */
        void charge(double airT, double skinT, double coreT) {
            grid.rebuildConductances();
            for (int[] p : air) {
                grid.setTemperature(p[0], p[1], p[2], airT);
            }
            for (int[] p : walls) {
                grid.setTemperature(p[0], p[1], p[2], coreT);
                if (grid.hasSkin(p[0], p[1], p[2])) {
                    grid.setSkinTemperature(p[0], p[1], p[2], skinT);
                }
            }
        }

        void fire(int x, int y, int z, double watts) {
            grid.setSource(x, y, z, watts);
        }

        void step(double dt, int steps) {
            for (int i = 0; i < steps; i++) {
                solver.step(grid, dt);
            }
        }

        double airAverage() {
            double sum = 0.0;
            for (int[] p : air) {
                sum += grid.getTemperature(p[0], p[1], p[2]);
            }
            return sum / air.size();
        }

        double retention(double peak) {
            return (airAverage() - ENV) / (peak - ENV);
        }
    }

    private TestRooms() {
    }
}
