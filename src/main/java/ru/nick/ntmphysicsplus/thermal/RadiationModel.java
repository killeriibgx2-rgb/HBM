package ru.nick.ntmphysicsplus.thermal;

/**
 * Radiative exchange between hot cells and visible surfaces.
 * <p>
 * Hot cells (air or solid, T above a threshold, emissivity &gt; 0) cast voxel rays
 * through transparent gas cells; the first solid cell along each ray becomes a
 * view-factor pair. Exchange is integrated implicitly per pair with the exact
 * divided difference of T⁴ — unconditionally stable and energy-conservative.
 */
public final class RadiationModel {

    public static final double SIGMA = 5.670374419e-8;
    /** Voxel rays are cast in these directions (26-connected neighbourhood). */
    private static final int MAX_PAIRS = 20000;
    private static final double MAX_RANGE_CELLS = 16.0;

    private int[] ax = new int[256];
    private int[] ay = new int[256];
    private int[] az = new int[256];
    private int[] bx = new int[256];
    private int[] by = new int[256];
    private int[] bz = new int[256];
    private double[] f = new double[256];
    private int pairCount;

    /** Rebuilds the pair list from all hot cells in the grid. */
    public void rebuild(ThermalGrid grid, double hotThreshold) {
        pairCount = 0;
        LongMap<Brick> bricks = grid.bricksRaw();
        int cap = bricks.capacity();
        for (int slot = 0; slot < cap && pairCount < MAX_PAIRS; slot++) {
            Brick b = bricks.valueAt(slot);
            if (b == null) {
                continue;
            }
            for (int i = 0; i < Brick.CELLS && pairCount < MAX_PAIRS; i++) {
                if (!b.present[i] || b.t[i] < hotThreshold) {
                    continue;
                }
                ThermalMaterial m = grid.materials().get(b.mat[i]);
                if (m.emissivity <= 0.0) {
                    continue;
                }
                int lx = i % Brick.SIZE;
                int lz = (i / Brick.SIZE) % Brick.SIZE;
                int ly = i / (Brick.SIZE * Brick.SIZE);
                castRays(grid, b.originX + lx, b.originY + ly, b.originZ + lz, m.emissivity);
            }
        }
    }

    private void castRays(ThermalGrid grid, int cx, int cy, int cz, double emissivity) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx == 0 && dy == 0 && dz == 0) {
                        continue;
                    }
                    if (pairCount >= MAX_PAIRS) {
                        return;
                    }
                    march(grid, cx, cy, cz, dx, dy, dz, emissivity);
                }
            }
        }
    }

    /**
     * Marches from the hot cell along (dx,dy,dz) through gas cells (transparent),
     * stops at the first solid cell. View factor per ray: cos²-weighted slice of
     * the hemisphere (axis rays see more than corner rays).
     */
    private void march(ThermalGrid grid, int cx, int cy, int cz, int dx, int dy, int dz, double emissivity) {
        double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
        double step = 0.4; // in cells along the ray
        double ux = dx / len, uy = dy / len, uz = dz / len;
        int lastX = cx, lastY = cy, lastZ = cz;
        for (double r = 1.0; r <= MAX_RANGE_CELLS; r += step) {
            int x = (int) Math.floor(cx + 0.5 + ux * r);
            int y = (int) Math.floor(cy + 0.5 + uy * r);
            int z = (int) Math.floor(cz + 0.5 + uz * r);
            if (x == lastX && y == lastY && z == lastZ) {
                continue;
            }
            lastX = x; lastY = y; lastZ = z;
            if (!grid.hasCell(x, y, z)) {
                return; // out of the simulated domain: no view
            }
            ThermalMaterial m = grid.materials().get(grid.getMaterial(x, y, z));
            if (!m.gas) {
                // first solid hit — radiative pair
                if (m.emissivity > 0.0 && grid.getTemperature(x, y, z) != grid.getTemperature(cx, cy, cz)) {
                    double cosFactor = 1.0 / len; // axis rays (len=1) beat corners (len=√3)
                    double viewFactor = Math.min(0.25, cosFactor * 0.15);
                    addPair(cx, cy, cz, x, y, z, viewFactor * emissivity * m.emissivity);
                }
                return;
            }
        }
    }

    private void addPair(int ax, int ay, int az, int bx, int by, int bz, double factor) {
        int n = pairCount;
        if (n == this.ax.length) {
            int cap = Math.min(MAX_PAIRS, n * 2);
            this.ax = grow(this.ax, cap);
            this.ay = grow(this.ay, cap);
            this.az = grow(this.az, cap);
            this.bx = grow(this.bx, cap);
            this.by = grow(this.by, cap);
            this.bz = grow(this.bz, cap);
            this.f = grow(this.f, cap);
        }
        this.ax[n] = ax; this.ay[n] = ay; this.az[n] = az;
        this.bx[n] = bx; this.by[n] = by; this.bz[n] = bz;
        this.f[n] = factor;
        pairCount++;
    }

    private static int[] grow(int[] a, int cap) {
        int[] r = new int[cap];
        System.arraycopy(a, 0, r, 0, a.length);
        return r;
    }

    private static double[] grow(double[] a, int cap) {
        double[] r = new double[cap];
        System.arraycopy(a, 0, r, 0, a.length);
        return r;
    }

    /**
     * Applies implicit pairwise exchange for one step (dt).
     * Q = σ·ε·F·A·(Ti⁴−Tj⁴); linearised with the exact divided difference
     * G = σ·ε·F·A·(Ti²+Tj²)·(Ti+Tj), then solved exactly for the two-node system
     * (conservative and unconditionally stable).
     */
    public void exchange(ThermalGrid grid, double dt) {
        double area = ThermalGrid.CELL_SIZE * ThermalGrid.CELL_SIZE;
        for (int n = 0; n < pairCount; n++) {
            double ti = grid.getTemperature(ax[n], ay[n], az[n]);
            double tj = grid.getTemperature(bx[n], by[n], bz[n]);
            double dT = ti - tj;
            if (dT == 0.0) {
                continue;
            }
            double g0 = SIGMA * f[n] * area;
            double gLin = g0 * (ti * ti + tj * tj) * (ti + tj);
            if (gLin <= 0.0) {
                continue;
            }
            double ci = grid.cellCapacity(ax[n], ay[n], az[n]);
            double cj = grid.cellCapacity(bx[n], by[n], bz[n]);
            double cSum = ci + cj;
            if (cSum <= 0.0) {
                continue;
            }
            double mean = (ci * ti + cj * tj) / cSum;
            double decay = Math.exp(-gLin * (1.0 / ci + 1.0 / cj) * dt);
            grid.setTemperature(ax[n], ay[n], az[n], mean + (ti - mean) * decay);
            grid.setTemperature(bx[n], by[n], bz[n], mean + (tj - mean) * decay);
        }
    }

    public int pairCount() {
        return pairCount;
    }
}
