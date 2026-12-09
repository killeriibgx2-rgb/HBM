package ru.nick.ntmphysicsplus.radiation;

import ru.nick.ntmphysicsplus.thermal.MaterialRegistry;

/**
 * Radiation attenuation coefficients Σ (1/m) per engine material.
 * Gameplay values: a 1 m concrete wall passes ~22% of the dose rate,
 * a 1 m lead wall ~0.7% — shields work as physics, not superstition.
 */
public final class RadMaterials {

    /** Per {@link MaterialRegistry} id. */
    private static final double[] SIGMA = {
            0.0,  // air
            1.5,  // concrete
            1.0,  // brick
            1.2,  // stone
            0.6,  // soil
            0.6,  // sand
            0.5,  // wood
            0.35, // wool
            1.0,  // glass
            2.0,  // steel
            2.0,  // copper
            5.0,  // lead
            1.2,  // graphite
            1.2,  // water
            1.2,  // lava
            2.0,  // obsidian
            2.5,  // armo concrete
            0.4,  // insulation
    };

    private RadMaterials() {
    }

    /** Attenuation coefficient of an engine material, 1/m. */
    public static double sigma(int materialId) {
        if (materialId < 0 || materialId >= SIGMA.length) {
            return 1.2;
        }
        return SIGMA[materialId];
    }
}
