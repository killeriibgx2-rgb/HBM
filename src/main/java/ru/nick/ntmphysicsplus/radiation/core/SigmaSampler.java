package ru.nick.ntmphysicsplus.radiation.core;

/**
 * Linear attenuation coefficient Σ (1/m) at a world point.
 * Implemented over the Minecraft world in the glue layer, and over analytic
 * shapes in the tests.
 */
public interface SigmaSampler {

    double sigma(double x, double y, double z);
}
