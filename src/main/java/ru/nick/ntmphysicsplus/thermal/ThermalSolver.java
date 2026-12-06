package ru.nick.ntmphysicsplus.thermal;

/**
 * Implicit thermal solver on the sparse grid.
 * <p>
 * Scheme: Backward-Euler Douglas ADI — three tridiagonal sweeps (X, Y, Z),
 * unconditionally stable on material contrasts (steel/air/wool at 0.5 m cells),
 * solved in doubles. Energy is conserved exactly per step in adiabatic boxes
 * (all boundary conductances zero, no frozen bricks).
 * <p>
 * Extra physics over pure conduction:
 * <ul>
 *   <li>buoyant/eddy air mixing — dynamic conductances on air–air faces
 *       (hot plume rise + turbulent entrainment),</li>
 *   <li>solid↔air convective film (h = 6 W/(m²·K)) built into face conductances,</li>
 *   <li>radiation — view-factor pairs along voxel rays, implicit pairwise exchange.</li>
 * </ul>
 */
public final class ThermalSolver {

    /** Air mixing: base turbulent conductivity on air–air faces, W/(m·K). */
    public double airMixBase = 0.06;
    /** Air mixing: buoyancy coefficient (h ≈ airBuoyancy·sqrt(ΔT)). */
    public double airBuoyancy = 1.2;
    /** Air mixing: cap on vertical (buoyant) conductivity, W/(m·K). */
    public double airBuoyancyCap = 6.0;
    /** Air mixing: coefficient for horizontal entrainment faces. */
    public double airEntrainment = 0.35;
    /** Air mixing: cap on horizontal conductivity, W/(m·K). */
    public double airEntrainmentCap = 2.0;

    public boolean radiationEnabled = true;
    /** Hot-cell threshold above env for radiation sources, °C. */
    public double radiationThreshold = 5.0;

    private final RadiationModel radiation = new RadiationModel();

    // line scratch buffers (grown on demand)
    private double[] sC = new double[64];
    private double[] sGPlus = new double[64];
    private double[] sGMinus = new double[64];
    private double[] sRhs = new double[64];
    private double[] sOut = new double[64];
    private boolean[] sActive = new boolean[64];
    private double[] thA = new double[64];
    private double[] thB = new double[64];
    private double[] thD = new double[64];
    private double[] thX = new double[64];

    /** Advances the grid by one physics step (dt seconds). */
    public void step(ThermalGrid grid, double dt) {
        if (grid.isConductancesDirty()) {
            grid.rebuildConductances();
        }
        snapshotTemperatures(grid);
        updateDynamicConductances(grid);

        sweep(grid, 0, dt);
        sweep(grid, 1, dt);
        sweep(grid, 2, dt);

        exchangeSkin(grid, dt);

        if (radiationEnabled) {
            radiation.rebuild(grid, grid.envTemperature() + radiationThreshold);
            radiation.exchange(grid, dt);
        }

        grid.updateSleepState();
    }

    /**
     * Implicit pairwise exchanges of the surface skin model (conservative,
     * unconditionally stable — exact two-node exponential update):
     * skin↔core (conduction into the block) and skin↔air (convective film).
     */
    private void exchangeSkin(ThermalGrid grid, double dt) {
        LongMap<Brick> bricks = grid.bricksRaw();
        int cap = bricks.capacity();
        // skin ↔ core
        for (int slot = 0; slot < cap; slot++) {
            Brick b = bricks.valueAt(slot);
            if (b == null) {
                continue;
            }
            for (int i = 0; i < Brick.CELLS; i++) {
                if (!b.present[i] || b.sleeping || Double.isNaN(b.skinT[i])) {
                    continue;
                }
                double ts = b.skinT[i];
                double tc = b.t[i];
                double cs = b.skinC[i];
                double cc = b.c[i];
                double g = b.skinG[i];
                double mean = (cs * ts + cc * tc) / (cs + cc);
                double decay = Math.exp(-g * (1.0 / cs + 1.0 / cc) * dt);
                b.skinT[i] = mean + (ts - mean) * decay;
                b.t[i] = mean + (tc - mean) * decay;
            }
        }
        // skin ↔ air (convective film, g = h·A per pair)
        double gFilm = ThermalGrid.FILM_H * ThermalGrid.CELL_SIZE * ThermalGrid.CELL_SIZE;
        int pairs = grid.skinAirPairCount();
        for (int n = 0; n < pairs; n++) {
            Brick sb = grid.brickOrNull(grid.skinAx(n), grid.skinAy(n), grid.skinAz(n));
            int si = Brick.index(grid.skinAx(n) & 3, grid.skinAy(n) & 3, grid.skinAz(n) & 3);
            if (sb == null || sb.sleeping || Double.isNaN(sb.skinT[si])) {
                continue;
            }
            Brick ab = grid.brickOrNull(grid.skinAirX(n), grid.skinAirY(n), grid.skinAirZ(n));
            int ai = Brick.index(grid.skinAirX(n) & 3, grid.skinAirY(n) & 3, grid.skinAirZ(n) & 3);
            if (ab == null || ab.sleeping || !ab.present[ai]) {
                continue;
            }
            double ts = sb.skinT[si];
            double ta = ab.t[ai];
            double cs = sb.skinC[si];
            double ca = ab.c[ai];
            double mean = (cs * ts + ca * ta) / (cs + ca);
            double decay = Math.exp(-gFilm * (1.0 / cs + 1.0 / ca) * dt);
            sb.skinT[si] = mean + (ts - mean) * decay;
            ab.t[ai] = mean + (ta - mean) * decay;
        }
    }

    private void snapshotTemperatures(ThermalGrid grid) {
        LongMap<Brick> bricks = grid.bricksRaw();
        int cap = bricks.capacity();
        for (int slot = 0; slot < cap; slot++) {
            Brick b = bricks.valueAt(slot);
            if (b != null) {
                System.arraycopy(b.t, 0, b.tPrev, 0, Brick.CELLS);
            }
        }
    }

    /**
     * Turbulent/buoyant exchange on air–air faces. Vertical faces get the full
     * buoyancy term when hot is below cold (unstable stratification); horizontal
     * faces get weaker entrainment mixing driven by |ΔT|.
     */
    private void updateDynamicConductances(ThermalGrid grid) {
        double g0 = ThermalGrid.CELL_SIZE;
        LongMap<Brick> bricks = grid.bricksRaw();
        int cap = bricks.capacity();
        for (int slot = 0; slot < cap; slot++) {
            Brick b = bricks.valueAt(slot);
            if (b == null) {
                continue;
            }
            for (int i = 0; i < Brick.CELLS; i++) {
                b.gDynX[i] = 0.0;
                b.gDynY[i] = 0.0;
                b.gDynZ[i] = 0.0;
                if (!b.present[i] || !grid.materials().get(b.mat[i]).gas) {
                    continue;
                }
                int lx = i % Brick.SIZE;
                int lz = (i / Brick.SIZE) % Brick.SIZE;
                int ly = i / (Brick.SIZE * Brick.SIZE);
                int cx = b.originX + lx, cy = b.originY + ly, cz = b.originZ + lz;
                b.gDynY[i] = g0 * verticalMix(grid, b.t[i], cx, cy + 1, cz);
                b.gDynX[i] = g0 * horizontalMix(grid, b.t[i], cx + 1, cy, cz);
                b.gDynZ[i] = g0 * horizontalMix(grid, b.t[i], cx, cy, cz + 1);
            }
        }
    }

    private double verticalMix(ThermalGrid grid, double tSelf, int cx, int cy, int cz) {
        if (!isGasAt(grid, cx, cy, cz)) {
            return 0.0;
        }
        double dT = tSelf - grid.getTemperature(cx, cy, cz);
        double k = airMixBase;
        if (dT > 0.0) {
            k += Math.min(airBuoyancyCap - airMixBase, airBuoyancy * Math.sqrt(dT));
        }
        return Math.min(k, airBuoyancyCap);
    }

    private double horizontalMix(ThermalGrid grid, double tSelf, int cx, int cy, int cz) {
        if (!isGasAt(grid, cx, cy, cz)) {
            return 0.0;
        }
        double dT = Math.abs(tSelf - grid.getTemperature(cx, cy, cz));
        double k = airMixBase + Math.min(airEntrainmentCap - airMixBase, airEntrainment * Math.sqrt(dT));
        return Math.min(k, airEntrainmentCap);
    }

    private boolean isGasAt(ThermalGrid grid, int cx, int cy, int cz) {
        return grid.hasCell(cx, cy, cz) && grid.materials().get(grid.getMaterial(cx, cy, cz)).gas;
    }

    // ------------------------------------------------------------------ sweeps

    /**
     * One Douglas-ADI directional sweep. axis: 0 = X, 1 = Y, 2 = Z.
     * <pre>
     * Sweep 0: (C/dt + B + Lx)·T*   = b − (Ly+Lz)·Tn
     * Sweep 1: (C/dt + B + Ly)·T**  = b − Lx·T* − Lz·Tn
     * Sweep 2: (C/dt + B + Lz)·Tn+1 = b − Lx·T* − Ly·T**
     * </pre>
     * b = C/dt·Tn + q + B·Tenv. Sleeping bricks are frozen (Dirichlet neighbours).
     */
    private void sweep(ThermalGrid grid, int axis, double dt) {
        int minX = grid.minCellX(), maxX = grid.maxCellX();
        int minY = grid.minCellY(), maxY = grid.maxCellY();
        int minZ = grid.minCellZ(), maxZ = grid.maxCellZ();
        if (minX > maxX) {
            return;
        }
        int lineStart, lineEnd, aStart, aEnd, bStart, bEnd;
        if (axis == 0) {
            lineStart = minX; lineEnd = maxX;
            aStart = minY; aEnd = maxY;
            bStart = minZ; bEnd = maxZ;
        } else if (axis == 1) {
            lineStart = minY; lineEnd = maxY;
            aStart = minX; aEnd = maxX;
            bStart = minZ; bEnd = maxZ;
        } else {
            lineStart = minZ; lineEnd = maxZ;
            aStart = minX; aEnd = maxX;
            bStart = minY; bEnd = maxY;
        }

        int len = lineEnd - lineStart + 1;
        ensureCapacity(len);

        for (int a = aStart; a <= aEnd; a++) {
            for (int b = bStart; b <= bEnd; b++) {
                int cx = 0, cy = 0, cz = 0;
                if (axis == 0) {
                    cy = a; cz = b;
                } else if (axis == 1) {
                    cx = a; cz = b;
                } else {
                    cx = a; cy = b;
                }

                // ---- gather the line into flat scratch ----
                int n = 0;
                boolean anyActive = false;
                for (int p = lineStart; p <= lineEnd; p++) {
                    if (axis == 0) cx = p; else if (axis == 1) cy = p; else cz = p;
                    Brick brick = grid.bricksRaw().get(ThermalGrid.brickKey(cx >> 2, cy >> 2, cz >> 2));
                    int idx = Brick.index(cx & 3, cy & 3, cz & 3);
                    boolean present = brick != null && brick.present[idx];
                    boolean active = present && !brick.sleeping;
                    sActive[n] = active;
                    if (active) {
                        anyActive = true;
                        sC[n] = brick.c[idx] / dt + brick.gb[idx];
                        sRhs[n] = brick.c[idx] * brick.t[idx] / dt + brick.q[idx]
                                + brick.gb[idx] * grid.envTemperature();

                        // sweep-axis faces: +side and -side
                        double gPlus = faceGTotal(brick, idx, axis);
                        double gMinus = 0.0;
                        Brick pb = neighbourBrick(grid, cx, cy, cz, axis, -1);
                        if (pb != null) {
                            int pIdx = neighbourIndex(cx, cy, cz, axis, -1);
                            if (pb.present[pIdx]) {
                                gMinus = faceGTotal(pb, pIdx, axis);
                            }
                        }
                        // +side neighbour state
                        Brick nb = neighbourBrick(grid, cx, cy, cz, axis, +1);
                        int nIdx = neighbourIndex(cx, cy, cz, axis, +1);
                        boolean nActive = nb != null && nb.present[nIdx] && !nb.sleeping;
                        boolean nFrozen = nb != null && nb.present[nIdx] && nb.sleeping;
                        int pIdx = neighbourIndex(cx, cy, cz, axis, -1);
                        boolean pActive = pb != null && pb.present[pIdx] && !pb.sleeping;
                        boolean pFrozen = pb != null && pb.present[pIdx] && pb.sleeping;

                        // every existing sweep-axis face contributes to the diagonal;
                        // frozen neighbours also contribute G·T_frozen to the RHS
                        sC[n] += gPlus + gMinus;
                        if (nFrozen) {
                            sRhs[n] += gPlus * nb.t[nIdx];
                        }
                        if (pFrozen) {
                            sRhs[n] += gMinus * pb.t[pIdx];
                        }
                        sGPlus[n] = nActive ? gPlus : 0.0;
                        sGMinus[n] = pActive ? gMinus : 0.0;

                        // non-sweep-axis faces of the Douglas RHS at staged temperatures
                        sRhs[n] -= offAxisTerms(grid, cx, cy, cz, axis, brick, idx);
                    } else {
                        sC[n] = 0.0;
                        sGPlus[n] = 0.0;
                        sGMinus[n] = 0.0;
                        sRhs[n] = 0.0;
                    }
                    n++;
                }

                if (!anyActive) {
                    continue;
                }

                // ---- solve contiguous active runs (frozen/absent cells break runs) ----
                int i = 0;
                while (i < n) {
                    if (!sActive[i]) {
                        i++;
                        continue;
                    }
                    int runStart = i;
                    while (i < n && sActive[i]) {
                        i++;
                    }
                    solveRun(runStart, i - runStart);
                }

                // ---- scatter the results into the proper stage array ----
                n = 0;
                for (int p = lineStart; p <= lineEnd; p++) {
                    if (axis == 0) cx = p; else if (axis == 1) cy = p; else cz = p;
                    if (sActive[n]) {
                        Brick brick = grid.bricksRaw().get(ThermalGrid.brickKey(cx >> 2, cy >> 2, cz >> 2));
                        int idx = Brick.index(cx & 3, cy & 3, cz & 3);
                        if (axis == 0) {
                            brick.t1[idx] = sOut[n];
                        } else if (axis == 1) {
                            brick.t2[idx] = sOut[n];
                        } else {
                            brick.t[idx] = sOut[n];
                        }
                    }
                    n++;
                }
            }
        }
    }

    private static Brick neighbourBrick(ThermalGrid grid, int cx, int cy, int cz, int axis, int dir) {
        int nx = cx, ny = cy, nz = cz;
        if (axis == 0) nx += dir; else if (axis == 1) ny += dir; else nz += dir;
        return grid.bricksRaw().get(ThermalGrid.brickKey(nx >> 2, ny >> 2, nz >> 2));
    }

    private static int neighbourIndex(int cx, int cy, int cz, int axis, int dir) {
        int nx = cx, ny = cy, nz = cz;
        if (axis == 0) nx += dir; else if (axis == 1) ny += dir; else nz += dir;
        return Brick.index(nx & 3, ny & 3, nz & 3);
    }

    private static double faceGTotal(Brick b, int idx, int axis) {
        if (axis == 0) return b.gx[idx] + b.gDynX[idx];
        if (axis == 1) return b.gy[idx] + b.gDynY[idx];
        return b.gz[idx] + b.gDynZ[idx];
    }

    /**
     * Σ G·(T_self_stage − T_neighbour_stage) over the two non-sweep axes.
     * Stage array per face follows the Douglas scheme:
     * sweep 0 → Y,Z faces at Tn; sweep 1 → X at T*, Z at Tn; sweep 2 → X at T*, Y at T**.
     */
    private double offAxisTerms(ThermalGrid grid, int cx, int cy, int cz, int sweepAxis, Brick self, int selfIdx) {
        double sum = 0.0;
        for (int faceAxis = 0; faceAxis < 3; faceAxis++) {
            if (faceAxis == sweepAxis) {
                continue;
            }
            // +side face
            double gPlus = faceGTotal(self, selfIdx, faceAxis);
            if (gPlus != 0.0) {
                double tSelf = stageAt(self, selfIdx, sweepAxis, faceAxis);
                Brick nb = neighbourBrick(grid, cx, cy, cz, faceAxis, +1);
                int nIdx = neighbourIndex(cx, cy, cz, faceAxis, +1);
                sum += gPlus * (tSelf - stageAt(nb, nIdx, sweepAxis, faceAxis));
            }
            // -side face (conductance is stored on the -side neighbour)
            Brick pb = neighbourBrick(grid, cx, cy, cz, faceAxis, -1);
            if (pb != null) {
                int pIdx = neighbourIndex(cx, cy, cz, faceAxis, -1);
                if (pb.present[pIdx]) {
                    double gMinus = faceGTotal(pb, pIdx, faceAxis);
                    if (gMinus != 0.0) {
                        double tSelf = stageAt(self, selfIdx, sweepAxis, faceAxis);
                        sum += gMinus * (tSelf - stageAt(pb, pIdx, sweepAxis, faceAxis));
                    }
                }
            }
        }
        return sum;
    }

    /** Stage temperature of a cell for a face during a given sweep (see offAxisTerms). */
    private static double stageAt(Brick b, int idx, int sweepAxis, int faceAxis) {
        if (b.sleeping) {
            return b.t[idx];
        }
        if (sweepAxis == 0) {
            return b.t[idx];
        }
        if (sweepAxis == 1) {
            return faceAxis == 0 ? b.t1[idx] : b.t[idx];
        }
        // sweep 2: X faces at T*, Y faces at T**
        return faceAxis == 1 ? b.t2[idx] : b.t1[idx];
    }

    /** Thomas algorithm on the active run [start, start+len). Result into sOut. */
    private void solveRun(int start, int len) {
        for (int j = 0; j < len; j++) {
            int i = start + j;
            thB[j] = sC[i];
            thA[j] = j > 0 ? -sGMinus[i] : 0.0;
            thD[j] = j < len - 1 ? -sGPlus[i] : 0.0;
            thX[j] = sRhs[i];
        }
        for (int j = 1; j < len; j++) {
            double w = thA[j] / thB[j - 1];
            thB[j] -= w * thD[j - 1];
            thX[j] -= w * thX[j - 1];
        }
        sOut[start + len - 1] = thX[len - 1] / thB[len - 1];
        for (int j = len - 2; j >= 0; j--) {
            sOut[start + j] = (thX[j] - thD[j] * sOut[start + j + 1]) / thB[j];
        }
    }

    private void ensureCapacity(int len) {
        if (sC.length < len) {
            sC = new double[len];
            sGPlus = new double[len];
            sGMinus = new double[len];
            sRhs = new double[len];
            sOut = new double[len];
            sActive = new boolean[len];
            thA = new double[len];
            thB = new double[len];
            thD = new double[len];
            thX = new double[len];
        }
    }

    public RadiationModel radiation() {
        return radiation;
    }
}
