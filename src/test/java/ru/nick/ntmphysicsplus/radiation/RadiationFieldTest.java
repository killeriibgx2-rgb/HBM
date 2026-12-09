package ru.nick.ntmphysicsplus.radiation;

import org.junit.jupiter.api.Test;
import ru.nick.ntmphysicsplus.radiation.core.Isotope;
import ru.nick.ntmphysicsplus.radiation.core.RadSource;
import ru.nick.ntmphysicsplus.radiation.core.RadiationField;
import ru.nick.ntmphysicsplus.radiation.core.SigmaSampler;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Physics tests for the radiation field: inverse-square falloff, material
 * attenuation (Beer-Lambert), superposition, isotope decay and range limits.
 */
public class RadiationFieldTest {

    private static final double EPS = 1.0e-9;

    /** Vacuum: no attenuation anywhere. */
    private static final SigmaSampler VACUUM = new SigmaSampler() {
        @Override
        public double sigma(double x, double y, double z) {
            return 0.0;
        }
    };

    /** Constant attenuation everywhere. */
    private static SigmaSampler uniform(final double sigma) {
        return new SigmaSampler() {
            @Override
            public double sigma(double x, double y, double z) {
                return sigma;
            }
        };
    }

    /** Attenuation only inside the slab x ∈ [1, 2]. */
    private static SigmaSampler slab(final double sigma) {
        return new SigmaSampler() {
            @Override
            public double sigma(double x, double y, double z) {
                return (x >= 1.0 && x < 2.0) ? sigma : 0.0;
            }
        };
    }

    @Test
    public void inverseSquareInVacuum() {
        RadSource s = new RadSource(0, 0, 0, 4.0 * Math.PI, Isotope.CONSTANT, -1);
        double rate = RadiationField.doseRateAt(5, 0, 0, Collections.singletonList(s), VACUUM, 0);
        // S/(4π·r²) with S = 4π gives exactly 1/r²
        assertEquals(1.0 / 25.0, rate, EPS);
    }

    @Test
    public void distanceFloorPreventsSingularity() {
        RadSource s = new RadSource(0, 0, 0, 4.0 * Math.PI, Isotope.CONSTANT, -1);
        double rate = RadiationField.doseRateAt(0.2, 0, 0, Collections.singletonList(s), VACUUM, 0);
        // r = 0.2 clamps to MIN_R = 1 → rate = 1
        assertEquals(1.0, rate, EPS);
    }

    @Test
    public void slabAttenuationIsBeerLambert() {
        RadSource s = new RadSource(0, 0, 0, 4.0 * Math.PI, Isotope.CONSTANT, -1);
        // sample at x = 3: slab [1,2] of σ = 2 is crossed fully → exp(-2·1)
        double rate = RadiationField.doseRateAt(3, 0, 0, Collections.singletonList(s), slab(2.0), 0);
        assertEquals(Math.exp(-2.0) / 9.0, rate, 1.0e-6);
    }

    @Test
    public void uniformMaterialAttenuatesOverDistance() {
        RadSource s = new RadSource(0, 0, 0, 4.0 * Math.PI, Isotope.CONSTANT, -1);
        // r = 1.5, σ = 10: samples beyond SOURCE_CLEARANCE = 0.5 → τ = 10 · (1.5 - 0.5)
        double rate = RadiationField.doseRateAt(1.5, 0, 0, Collections.singletonList(s), uniform(10.0), 0);
        double expected = Math.exp(-10.0) / (1.5 * 1.5);
        assertEquals(expected, rate, 1.0e-6);
    }

    @Test
    public void superpositionAddsContributions() {
        RadSource a = new RadSource(0, 0, 0, 4.0 * Math.PI, Isotope.CONSTANT, -1);
        RadSource b = new RadSource(4, 0, 0, 4.0 * Math.PI, Isotope.CONSTANT, -1);
        double together = RadiationField.doseRateAt(2, 0, 0, Arrays.asList(a, b), VACUUM, 0);
        double onlyA = RadiationField.doseRateAt(2, 0, 0, Collections.singletonList(a), VACUUM, 0);
        double onlyB = RadiationField.doseRateAt(2, 0, 0, Collections.singletonList(b), VACUUM, 0);
        assertEquals(onlyA + onlyB, together, EPS);
    }

    @Test
    public void sourcesBeyondMaxRangeAreIgnored() {
        RadSource far = new RadSource(RadiationField.MAX_RANGE + 1, 0, 0, 1000, Isotope.CONSTANT, -1);
        double rate = RadiationField.doseRateAt(0, 0, 0, Collections.singletonList(far), VACUUM, 0);
        assertEquals(0.0, rate, EPS);
    }

    @Test
    public void halfLifeDecay() {
        assertEquals(1.0, Isotope.CS137.decayFactor(0), EPS);
        assertEquals(0.5, Isotope.CS137.decayFactor(Isotope.CS137.halfLifeSeconds), 1.0e-6);
        assertEquals(0.25, Isotope.CS137.decayFactor(2 * Isotope.CS137.halfLifeSeconds), 1.0e-6);
        assertEquals(1.0, Isotope.CONSTANT.decayFactor(1.0e12), EPS);
    }

    @Test
    public void decayingSourceWeakensOverTime() {
        RadSource s = new RadSource(0, 0, 0, 4.0 * Math.PI, Isotope.CO60, 0);
        double t0 = RadiationField.doseRateAt(2, 0, 0, Collections.singletonList(s), VACUUM, 0);
        double tHalf = RadiationField.doseRateAt(2, 0, 0, Collections.singletonList(s), VACUUM,
                Isotope.CO60.halfLifeSeconds);
        assertEquals(t0 / 2.0, tHalf, 1.0e-6);
    }

    @Test
    public void unknownAgeNeverDecays() {
        RadSource s = new RadSource(0, 0, 0, 4.0 * Math.PI, Isotope.CO60, -1);
        double t0 = RadiationField.doseRateAt(2, 0, 0, Collections.singletonList(s), VACUUM, 0);
        double late = RadiationField.doseRateAt(2, 0, 0, Collections.singletonList(s), VACUUM,
                100 * Isotope.CO60.halfLifeSeconds);
        assertEquals(t0, late, EPS);
    }

    @Test
    public void leadShieldsBetterThanConcrete() {
        RadSource s = new RadSource(0, 0, 0, 4.0 * Math.PI, Isotope.CONSTANT, -1);
        double throughConcrete = RadiationField.doseRateAt(3, 0, 0,
                Collections.singletonList(s), uniform(1.5), 0);
        double throughLead = RadiationField.doseRateAt(3, 0, 0,
                Collections.singletonList(s), uniform(5.0), 0);
        assertTrue(throughLead < throughConcrete / 100.0,
                "1 m of lead must cut dose rate by more than 100x versus concrete");
    }
}
