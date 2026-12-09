package ru.nick.ntmphysicsplus.radiation.core;

/**
 * One point emitter of ionizing radiation.
 * <p>
 * {@code strength} is the source term S₀ in (rad/s)·m²: the dose rate at
 * distance r in vacuum is {@code S·decay / (4π·r²)}. {@code bornSeconds < 0}
 * marks a source with unknown age (placed blocks) which never decays in game.
 */
public final class RadSource {

    public final double x;
    public final double y;
    public final double z;
    /** Source term S₀, (rad/s)·m². */
    public final double strength;
    public final Isotope isotope;
    /** World time (seconds) when the source appeared, or negative if unknown. */
    public final double bornSeconds;

    public RadSource(double x, double y, double z, double strength, Isotope isotope, double bornSeconds) {
        this.x = x;
        this.y = y;
        this.z = z;
        this.strength = strength;
        this.isotope = isotope == null ? Isotope.CONSTANT : isotope;
        this.bornSeconds = bornSeconds;
    }

    /** Current source term, (rad/s)·m². */
    public double strengthAt(double nowSeconds) {
        if (bornSeconds < 0) {
            return strength;
        }
        return strength * isotope.decayFactor(nowSeconds - bornSeconds);
    }
}
