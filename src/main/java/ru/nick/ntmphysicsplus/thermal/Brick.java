package ru.nick.ntmphysicsplus.thermal;

/**
 * Sparse AMR brick: a 4×4×4 block of cells with SoA flat arrays.
 * One brick covers 2 m × 2 m × 2 m at the default 0.5 m cell size.
 * All arrays are addressed by local cell index; no object churn in hot loops.
 */
public final class Brick {

    public static final int SIZE = 4;
    public static final int CELLS = SIZE * SIZE * SIZE;

    /** World cell coordinates of the (0,0,0) corner. */
    public final int originX;
    public final int originY;
    public final int originZ;

    /** Cell temperature, °C. */
    public final double[] t = new double[CELLS];
    /** Scratch: stage 1 temperature (ADI sweep 1 result). */
    public final double[] t1 = new double[CELLS];
    /** Scratch: stage 2 temperature (ADI sweep 2 result). */
    public final double[] t2 = new double[CELLS];
    /** Scratch: temperature at the start of the step (sleep tracking). */
    public final double[] tPrev = new double[CELLS];
    /** Cell heat capacity C = rhoCp·V, J/K. */
    public final double[] c = new double[CELLS];
    /** Volumetric source power, W. */
    public final double[] q = new double[CELLS];
    /** Static face conductance to the +X neighbour cell, W/K. */
    public final double[] gx = new double[CELLS];
    /** Static face conductance to the +Y neighbour cell, W/K. */
    public final double[] gy = new double[CELLS];
    /** Static face conductance to the +Z neighbour cell, W/K. */
    public final double[] gz = new double[CELLS];
    /** Dynamic (buoyancy/eddy) extra conductance on the +X face, W/K. */
    public final double[] gDynX = new double[CELLS];
    /** Dynamic (buoyancy/eddy) extra conductance on the +Y face, W/K. */
    public final double[] gDynY = new double[CELLS];
    /** Dynamic (buoyancy/eddy) extra conductance on the +Z face, W/K. */
    public final double[] gDynZ = new double[CELLS];
    /** Boundary conductance to the environment (soil Robin / ventilation), W/K. */
    public final double[] gb = new double[CELLS];
    /** Surface skin-node temperature for solid cells next to gas, °C (NaN = no skin). */
    public final double[] skinT = new double[CELLS];
    /** Skin-node heat capacity, J/K. */
    public final double[] skinC = new double[CELLS];
    /** Skin→core conductance, W/K. */
    public final double[] skinG = new double[CELLS];
    /** Material id per cell. */
    public final int[] mat = new int[CELLS];
    /** True if the cell exists in the simulated domain. */
    public final boolean[] present = new boolean[CELLS];

    /** Sleep state: frozen T, skipped by active updates. */
    public boolean sleeping;
    public int quietSteps;

    Brick(int originX, int originY, int originZ) {
        this.originX = originX;
        this.originY = originY;
        this.originZ = originZ;
        java.util.Arrays.fill(skinT, Double.NaN);
    }

    /** Local index of a cell inside this brick, bounds unchecked. */
    public static int index(int lx, int ly, int lz) {
        return lx + SIZE * (lz + SIZE * ly);
    }

    public boolean anyPresent() {
        for (int i = 0; i < CELLS; i++) {
            if (present[i]) {
                return true;
            }
        }
        return false;
    }

    public boolean anySource() {
        for (int i = 0; i < CELLS; i++) {
            if (present[i] && q[i] != 0.0) {
                return true;
            }
        }
        return false;
    }

    public double maxAbsDelta(double[] previous) {
        double m = 0.0;
        for (int i = 0; i < CELLS; i++) {
            if (present[i]) {
                double d = Math.abs(t[i] - previous[i]);
                if (d > m) {
                    m = d;
                }
            }
        }
        return m;
    }

    public void copyTemperaturesTo(double[] dst) {
        for (int i = 0; i < CELLS; i++) {
            dst[i] = t[i];
        }
    }
}
