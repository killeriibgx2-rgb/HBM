package ru.nick.ntmphysicsplus.thermal;

/**
 * Sparse thermal grid: cells live inside 4×4×4 bricks stored in a long-keyed map.
 * Cold untouched world costs zero memory and zero CPU — bricks are allocated
 * only around active zones (fires, machines, players).
 * <p>
 * Cell coordinates are integers at the finest resolution ({@link #CELL_SIZE} meters);
 * the MC bridge converts block coordinates to cells (2×2×2 cells per block at 0.5 m).
 */
public final class ThermalGrid {

    /** Cell edge length, meters. 0.5 m = 2³ cells per MC block (smooth gradients). */
    public static final double CELL_SIZE = 0.5;
    /** Cell volume, m³. */
    public static final double CELL_VOLUME = CELL_SIZE * CELL_SIZE * CELL_SIZE;
    /** Surface skin-layer thickness for solid cells next to gas, m. */
    public static final double SKIN_DEPTH = 0.1;
    /** Convective film coefficient at solid↔gas interfaces, W/(m²·K). */
    public static final double FILM_H = 6.0;

    private final LongMap<Brick> bricks = new LongMap<>();
    private final MaterialRegistry materials;

    private double envTemperature = 5.0;
    private boolean conductancesDirty = true;

    // skin↔air pair list (rebuilt with conductances)
    private int[] skinAx = new int[64];
    private int[] skinAy = new int[64];
    private int[] skinAz = new int[64];
    private int[] skinAirX = new int[64];
    private int[] skinAirY = new int[64];
    private int[] skinAirZ = new int[64];
    private int skinAirCount;

    private int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
    private int maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;

    /** Sleep control: brick sleeps after this many quiet steps. 0 disables sleeping. */
    public int sleepAfterQuietSteps = 30;
    /** Sleep control: max |ΔT| per step considered "quiet", °C. */
    public double sleepThreshold = 0.005;
    /** Sleep control: temperature gradient across a brick edge that wakes it, °C. */
    public double wakeThreshold = 0.5;

    public ThermalGrid(MaterialRegistry materials) {
        this.materials = materials;
    }

    public MaterialRegistry materials() {
        return materials;
    }

    public double envTemperature() {
        return envTemperature;
    }

    public void setEnvTemperature(double t) {
        this.envTemperature = t;
    }

    // ------------------------------------------------------------------ cells

    public boolean hasCell(int cx, int cy, int cz) {
        Brick b = bricks.get(brickKey(cx >> 2, cy >> 2, cz >> 2));
        return b != null && b.present[Brick.index(cx & 3, cy & 3, cz & 3)];
    }

    /** Allocates a cell with the given material and initial temperature = env. */
    public void addCell(int cx, int cy, int cz, int matId) {
        addCell(cx, cy, cz, matId, envTemperature);
    }

    public void addCell(int cx, int cy, int cz, int matId, double initialT) {
        Brick b = brickAt(cx >> 2, cy >> 2, cz >> 2, true);
        int i = Brick.index(cx & 3, cy & 3, cz & 3);
        if (!b.present[i]) {
            b.present[i] = true;
            updateExtent(cx, cy, cz);
        }
        b.mat[i] = matId;
        b.t[i] = initialT;
        b.tPrev[i] = initialT;
        b.c[i] = materials.get(matId).cellCapacity(CELL_SIZE);
        conductancesDirty = true;
    }

    public void setMaterial(int cx, int cy, int cz, int matId) {
        Brick b = requireBrick(cx, cy, cz);
        int i = Brick.index(cx & 3, cy & 3, cz & 3);
        b.mat[i] = matId;
        b.c[i] = materials.get(matId).cellCapacity(CELL_SIZE);
        conductancesDirty = true;
        wakeAround(cx, cy, cz);
    }

    public int getMaterial(int cx, int cy, int cz) {
        Brick b = bricks.get(brickKey(cx >> 2, cy >> 2, cz >> 2));
        if (b == null || !b.present[Brick.index(cx & 3, cy & 3, cz & 3)]) {
            return MaterialRegistry.AIR;
        }
        return b.mat[Brick.index(cx & 3, cy & 3, cz & 3)];
    }

    public void setTemperature(int cx, int cy, int cz, double t) {
        Brick b = requireBrick(cx, cy, cz);
        int i = Brick.index(cx & 3, cy & 3, cz & 3);
        b.t[i] = t;
    }

    /** Returns env temperature for cells outside the domain (sensible for sensors/sync). */
    public double getTemperature(int cx, int cy, int cz) {
        Brick b = bricks.get(brickKey(cx >> 2, cy >> 2, cz >> 2));
        if (b == null) {
            return envTemperature;
        }
        int i = Brick.index(cx & 3, cy & 3, cz & 3);
        return b.present[i] ? b.t[i] : envTemperature;
    }

    /** Volumetric source power in a cell, W. */
    public void setSource(int cx, int cy, int cz, double watts) {
        Brick b = requireBrick(cx, cy, cz);
        int i = Brick.index(cx & 3, cy & 3, cz & 3);
        b.q[i] = watts;
        wakeAround(cx, cy, cz);
    }

    public double getSource(int cx, int cy, int cz) {
        Brick b = bricks.get(brickKey(cx >> 2, cy >> 2, cz >> 2));
        if (b == null) {
            return 0.0;
        }
        return b.q[Brick.index(cx & 3, cy & 3, cz & 3)];
    }

    /** Heat capacity C of a cell, J/K (0 for cells outside the domain). */
    public double cellCapacity(int cx, int cy, int cz) {
        Brick b = bricks.get(brickKey(cx >> 2, cy >> 2, cz >> 2));
        if (b == null) {
            return 0.0;
        }
        int i = Brick.index(cx & 3, cy & 3, cz & 3);
        return b.present[i] ? b.c[i] : 0.0;
    }

    /** True if the cell has a surface skin node (solid next to gas). */
    public boolean hasSkin(int cx, int cy, int cz) {
        Brick b = bricks.get(brickKey(cx >> 2, cy >> 2, cz >> 2));
        if (b == null) {
            return false;
        }
        int i = Brick.index(cx & 3, cy & 3, cz & 3);
        return b.present[i] && !Double.isNaN(b.skinT[i]);
    }

    /** Surface (skin) temperature of a cell, °C; falls back to the cell temperature. */
    public double getSkinTemperature(int cx, int cy, int cz) {
        Brick b = bricks.get(brickKey(cx >> 2, cy >> 2, cz >> 2));
        if (b == null) {
            return envTemperature;
        }
        int i = Brick.index(cx & 3, cy & 3, cz & 3);
        return Double.isNaN(b.skinT[i]) ? (b.present[i] ? b.t[i] : envTemperature) : b.skinT[i];
    }

    /** Sets the surface (skin) temperature (used by tests and world initialisation). */
    public void setSkinTemperature(int cx, int cy, int cz, double t) {
        Brick b = bricks.get(brickKey(cx >> 2, cy >> 2, cz >> 2));
        if (b != null) {
            int i = Brick.index(cx & 3, cy & 3, cz & 3);
            if (b.present[i]) {
                b.skinT[i] = t;
            }
        }
    }

    /** Total stored energy including skins, J (for conservation checks). */
    public double energyTotal() {
        double e = 0.0;
        int cap = bricks.capacity();
        for (int slot = 0; slot < cap; slot++) {
            Brick b = bricks.valueAt(slot);
            if (b == null) {
                continue;
            }
            for (int i = 0; i < Brick.CELLS; i++) {
                if (b.present[i]) {
                    e += b.c[i] * b.t[i];
                    if (!Double.isNaN(b.skinT[i])) {
                        e += b.skinC[i] * b.skinT[i];
                    }
                }
            }
        }
        return e;
    }

    // --------------------------------------------------------- skin↔air pairs

    public int skinAirPairCount() {
        return skinAirCount;
    }

    public int skinAx(int n) { return skinAx[n]; }
    public int skinAy(int n) { return skinAy[n]; }
    public int skinAz(int n) { return skinAz[n]; }
    public int skinAirX(int n) { return skinAirX[n]; }
    public int skinAirY(int n) { return skinAirY[n]; }
    public int skinAirZ(int n) { return skinAirZ[n]; }

    /** Access to brick internals for the solver (same package). */
    Brick brickOrNull(int cx, int cy, int cz) {
        return bricks.get(brickKey(cx >> 2, cy >> 2, cz >> 2));
    }

    /** Boundary (soil Robin / ventilation) conductance to env temperature, W/K. */
    public void setBoundaryConductance(int cx, int cy, int cz, double g) {
        Brick b = requireBrick(cx, cy, cz);
        b.gb[Brick.index(cx & 3, cy & 3, cz & 3)] = g;
    }

    // ----------------------------------------------------------- conductances

    /** Rebuilds capacities, static face conductances, skin nodes and skin↔air pairs. */
    public void rebuildConductances() {
        double g0 = CELL_SIZE; // A/dx with A = dx²
        skinAirCount = 0;
        int cap = bricks.capacity();
        for (int slot = 0; slot < cap; slot++) {
            Brick b = bricks.valueAt(slot);
            if (b == null) {
                continue;
            }
            for (int i = 0; i < Brick.CELLS; i++) {
                if (!b.present[i]) {
                    continue;
                }
                int matId = b.mat[i];
                b.c[i] = materials.get(matId).cellCapacity(CELL_SIZE);
                int lx = i % Brick.SIZE;
                int lz = (i / Brick.SIZE) % Brick.SIZE;
                int ly = i / (Brick.SIZE * Brick.SIZE);
                int cx = b.originX + lx, cy = b.originY + ly, cz = b.originZ + lz;
                b.gx[i] = faceG(matId, cx + 1, cy, cz, g0);
                b.gy[i] = faceG(matId, cx, cy + 1, cz, g0);
                b.gz[i] = faceG(matId, cx, cy, cz + 1, g0);
            }
        }
        buildSkins();
        conductancesDirty = false;
    }

    /**
     * Surface skin model: every solid cell touching gas gets a thin surface node
     * (δ = {@link #SKIN_DEPTH}) connected to the core by conduction and to the gas
     * by the convective film (h = 6 W/(m²·K)). Air↔solid faces have zero direct
     * conductance — heat flows through the skin pair exchanges instead.
     */
    private void buildSkins() {
        int cap = bricks.capacity();
        for (int slot = 0; slot < cap; slot++) {
            Brick b = bricks.valueAt(slot);
            if (b == null) {
                continue;
            }
            for (int i = 0; i < Brick.CELLS; i++) {
                if (!b.present[i]) {
                    continue;
                }
                ThermalMaterial m = materials.get(b.mat[i]);
                if (m.gas) {
                    b.skinT[i] = Double.NaN;
                    continue;
                }
                int lx = i % Brick.SIZE;
                int lz = (i / Brick.SIZE) % Brick.SIZE;
                int ly = i / (Brick.SIZE * Brick.SIZE);
                int cx = b.originX + lx, cy = b.originY + ly, cz = b.originZ + lz;
                double area = 0.0;
                for (int axis = 0; axis < 3; axis++) {
                    for (int dir = -1; dir <= 1; dir += 2) {
                        int nx = cx + (axis == 0 ? dir : 0);
                        int ny = cy + (axis == 1 ? dir : 0);
                        int nz = cz + (axis == 2 ? dir : 0);
                        if (isGasCell(nx, ny, nz)) {
                            area += CELL_SIZE * CELL_SIZE;
                            addSkinAirPair(cx, cy, cz, nx, ny, nz);
                        }
                    }
                }
                if (area <= 0.0) {
                    b.skinT[i] = Double.NaN;
                    continue;
                }
                if (Double.isNaN(b.skinT[i])) {
                    b.skinT[i] = b.t[i]; // new skin starts at the cell temperature
                }
                b.skinC[i] = m.rhoCp * SKIN_DEPTH * area;
                b.skinG[i] = m.k * area / (CELL_SIZE * 0.5);
            }
        }
    }

    private boolean isGasCell(int cx, int cy, int cz) {
        Brick b = bricks.get(brickKey(cx >> 2, cy >> 2, cz >> 2));
        if (b == null) {
            return false;
        }
        int i = Brick.index(cx & 3, cy & 3, cz & 3);
        return b.present[i] && materials.get(b.mat[i]).gas;
    }

    private void addSkinAirPair(int sx, int sy, int sz, int ax, int ay, int az) {
        if (skinAirCount == skinAx.length) {
            int cap = skinAirCount * 2 + 16;
            skinAx = grow(skinAx, cap);
            skinAy = grow(skinAy, cap);
            skinAz = grow(skinAz, cap);
            skinAirX = grow(skinAirX, cap);
            skinAirY = grow(skinAirY, cap);
            skinAirZ = grow(skinAirZ, cap);
        }
        int n = skinAirCount++;
        skinAx[n] = sx;
        skinAy[n] = sy;
        skinAz[n] = sz;
        skinAirX[n] = ax;
        skinAirY[n] = ay;
        skinAirZ[n] = az;
    }

    private static int[] grow(int[] a, int cap) {
        int[] r = new int[cap];
        System.arraycopy(a, 0, r, 0, a.length);
        return r;
    }

    private double faceG(int matIdA, int cx, int cy, int cz, double g0) {
        Brick b = bricks.get(brickKey(cx >> 2, cy >> 2, cz >> 2));
        if (b == null) {
            return 0.0;
        }
        int i = Brick.index(cx & 3, cy & 3, cz & 3);
        if (!b.present[i]) {
            return 0.0;
        }
        int matIdB = b.mat[i];
        boolean airA = materials.get(matIdA).gas;
        boolean airB = materials.get(matIdB).gas;
        if (airA != airB) {
            // air↔solid faces go through the skin model (film + surface node), not here
            return 0.0;
        }
        double ka = materials.get(matIdA).k;
        double kb = materials.get(matIdB).k;
        return g0 * 2.0 * ka * kb / (ka + kb);
    }

    public boolean isConductancesDirty() {
        return conductancesDirty;
    }

    // ------------------------------------------------------------------ sleep

    /** Marks the brick containing the cell awake. */
    public void wakeAround(int cx, int cy, int cz) {
        Brick b = bricks.get(brickKey(cx >> 2, cy >> 2, cz >> 2));
        if (b != null) {
            b.sleeping = false;
            b.quietSteps = 0;
        }
    }

    /**
     * Updates sleep flags: a brick sleeps after N quiet steps (no sources inside),
     * and wakes when a neighbour brick edge gradient exceeds the wake threshold.
     */
    public void updateSleepState() {
        if (sleepAfterQuietSteps <= 0) {
            return;
        }
        int cap = bricks.capacity();
        for (int slot = 0; slot < cap; slot++) {
            Brick b = bricks.valueAt(slot);
            if (b == null) {
                continue;
            }
            if (b.sleeping) {
                if (b.anySource()) {
                    b.sleeping = false;
                    b.quietSteps = 0;
                    continue;
                }
                if (edgeGradient(b) > wakeThreshold) {
                    b.sleeping = false;
                    b.quietSteps = 0;
                }
                continue;
            }
            if (b.anySource()) {
                b.quietSteps = 0;
                continue;
            }
            if (b.maxAbsDelta(b.tPrev) < sleepThreshold) {
                b.quietSteps++;
                if (b.quietSteps >= sleepAfterQuietSteps) {
                    b.sleeping = true;
                }
            } else {
                b.quietSteps = 0;
            }
        }
    }

    /** Max |ΔT| between a sleeping brick's cells and the adjacent present cells. */
    private double edgeGradient(Brick b) {
        double worst = 0.0;
        for (int i = 0; i < Brick.CELLS; i++) {
            if (!b.present[i]) {
                continue;
            }
            int lx = i % Brick.SIZE;
            int lz = (i / Brick.SIZE) % Brick.SIZE;
            int ly = i / (Brick.SIZE * Brick.SIZE);
            int cx = b.originX + lx, cy = b.originY + ly, cz = b.originZ + lz;
            worst = Math.max(worst, neighbourDelta(b.t[i], cx + 1, cy, cz));
            worst = Math.max(worst, neighbourDelta(b.t[i], cx - 1, cy, cz));
            worst = Math.max(worst, neighbourDelta(b.t[i], cx, cy + 1, cz));
            worst = Math.max(worst, neighbourDelta(b.t[i], cx, cy - 1, cz));
            worst = Math.max(worst, neighbourDelta(b.t[i], cx, cy, cz + 1));
            worst = Math.max(worst, neighbourDelta(b.t[i], cx, cy, cz - 1));
        }
        return worst;
    }

    private double neighbourDelta(double tSelf, int cx, int cy, int cz) {
        if (!hasCell(cx, cy, cz)) {
            return 0.0;
        }
        return Math.abs(tSelf - getTemperature(cx, cy, cz));
    }

    // -------------------------------------------------------------- internals

    static long brickKey(int bx, int by, int bz) {
        return (bx & 0x1FFFFFL) | ((by & 0x1FFFFFL) << 21) | ((bz & 0x1FFFFFL) << 42);
    }

    Brick brickAt(int bx, int by, int bz, boolean create) {
        long key = brickKey(bx, by, bz);
        Brick b = bricks.get(key);
        if (b == null && create) {
            b = new Brick(bx << 2, by << 2, bz << 2);
            bricks.put(key, b);
        }
        return b;
    }

    private Brick requireBrick(int cx, int cy, int cz) {
        Brick b = brickAt(cx >> 2, cy >> 2, cz >> 2, true);
        int i = Brick.index(cx & 3, cy & 3, cz & 3);
        if (!b.present[i]) {
            b.present[i] = true;
            b.t[i] = envTemperature;
            b.tPrev[i] = envTemperature;
            b.c[i] = materials.get(b.mat[i]).cellCapacity(CELL_SIZE);
            updateExtent(cx, cy, cz);
            conductancesDirty = true;
        }
        return b;
    }

    private void updateExtent(int cx, int cy, int cz) {
        if (cx < minX) minX = cx;
        if (cy < minY) minY = cy;
        if (cz < minZ) minZ = cz;
        if (cx > maxX) maxX = cx;
        if (cy > maxY) maxY = cy;
        if (cz > maxZ) maxZ = cz;
    }

    public int brickCount() {
        return bricks.size();
    }

    public int cellCount() {
        int n = 0;
        int cap = bricks.capacity();
        for (int slot = 0; slot < cap; slot++) {
            Brick b = bricks.valueAt(slot);
            if (b != null) {
                for (int i = 0; i < Brick.CELLS; i++) {
                    if (b.present[i]) {
                        n++;
                    }
                }
            }
        }
        return n;
    }

    /** Iteration support for the solver: raw bricks. */
    LongMap<Brick> bricksRaw() {
        return bricks;
    }

    public void forEachCell(CellConsumer consumer) {
        int cap = bricks.capacity();
        for (int slot = 0; slot < cap; slot++) {
            Brick b = bricks.valueAt(slot);
            if (b == null) {
                continue;
            }
            for (int i = 0; i < Brick.CELLS; i++) {
                if (b.present[i]) {
                    int lx = i % Brick.SIZE;
                    int lz = (i / Brick.SIZE) % Brick.SIZE;
                    int ly = i / (Brick.SIZE * Brick.SIZE);
                    consumer.accept(b.originX + lx, b.originY + ly, b.originZ + lz, b.t[i]);
                }
            }
        }
    }

    public interface CellConsumer {
        void accept(int cx, int cy, int cz, double temperature);
    }

    public int minCellX() { return minX; }
    public int minCellY() { return minY; }
    public int minCellZ() { return minZ; }
    public int maxCellX() { return maxX; }
    public int maxCellY() { return maxY; }
    public int maxCellZ() { return maxZ; }
}
