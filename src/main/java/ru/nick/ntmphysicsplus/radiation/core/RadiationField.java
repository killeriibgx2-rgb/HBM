package ru.nick.ntmphysicsplus.radiation.core;

import java.util.Collection;

/**
 * Dose-rate field as a superposition of point sources with material
 * attenuation: {@code rate(p) = Σ_i S_i(t)·exp(-∫Σ dl) / (4π·r²)}.
 * <p>
 * Rays are marched through the material grid at {@link #STEP} m resolution
 * (midpoint rule), so shielding is the physical line integral through the
 * blocks between source and sample point. No per-block simulation, smooth
 * analytic gradients everywhere.
 */
public final class RadiationField {

    /** Ray march step, m (matches the engine cell size). */
    public static final double STEP = 0.5;
    /** Sources beyond this range contribute nothing, m. */
    public static final double MAX_RANGE = 48.0;
    /** Distance floor for the inverse-square law (source core size), m. */
    public static final double MIN_R = 1.0;
    /** Rays ignore material within this radius of the source center, m. */
    public static final double SOURCE_CLEARANCE = 0.5;

    private static final double FOUR_PI = 4.0 * Math.PI;

    private RadiationField() {
    }

    /** Total dose rate at a point, rad/s. */
    public static double doseRateAt(double px, double py, double pz,
                                    Collection<RadSource> sources, SigmaSampler sigma, double nowSeconds) {
        double rate = 0.0;
        for (RadSource s : sources) {
            rate += contribution(s, px, py, pz, sigma, nowSeconds);
        }
        return rate;
    }

    /** Dose rate contribution of one source at a point, rad/s. */
    public static double contribution(RadSource s, double px, double py, double pz,
                                      SigmaSampler sigma, double nowSeconds) {
        double dx = px - s.x, dy = py - s.y, dz = pz - s.z;
        double r = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (r > MAX_RANGE) {
            return 0.0;
        }
        double sNow = s.strengthAt(nowSeconds);
        if (sNow <= 0.0) {
            return 0.0;
        }
        double rEff = Math.max(r, MIN_R);
        double tau = opticalDepth(s.x, s.y, s.z, px, py, pz, sigma);
        return sNow * Math.exp(-tau) / (FOUR_PI * rEff * rEff);
    }

    /**
     * Optical depth ∫Σ dl between two points (midpoint rule, samples closer
     * than {@link #SOURCE_CLEARANCE} to the source are skipped).
     */
    public static double opticalDepth(double x1, double y1, double z1,
                                      double x2, double y2, double z2, SigmaSampler sigma) {
        double dx = x2 - x1, dy = y2 - y1, dz = z2 - z1;
        double r = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (r < STEP) {
            return 0.0;
        }
        int steps = (int) Math.ceil(r / STEP);
        double ds = r / steps;
        double ux = dx / r, uy = dy / r, uz = dz / r;
        double tau = 0.0;
        for (int i = 0; i < steps; i++) {
            double t = (i + 0.5) * ds;
            if (t < SOURCE_CLEARANCE) {
                continue;
            }
            tau += sigma.sigma(x1 + ux * t, y1 + uy * t, z1 + uz * t) * ds;
        }
        return tau;
    }
}
