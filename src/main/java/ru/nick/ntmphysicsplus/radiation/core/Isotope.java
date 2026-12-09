package ru.nick.ntmphysicsplus.radiation.core;

/**
 * Radioactive isotopes with real half-lives. The field decays source strength
 * as {@code 2^(-age/halfLife)}; {@link #CONSTANT} stands in for effectively
 * stable sources (long-lived waste mixes, ores).
 */
public enum Isotope {

    /** No measurable decay within a playthrough. */
    CONSTANT(Double.POSITIVE_INFINITY),
    /** Caesium-137, 30.17 years. */
    CS137(30.17 * 365.25 * 24 * 3600),
    /** Iodine-131, 8.02 days. */
    I131(8.02 * 24 * 3600),
    /** Strontium-90, 28.79 years. */
    SR90(28.79 * 365.25 * 24 * 3600),
    /** Cobalt-60, 5.27 years. */
    CO60(5.27 * 365.25 * 24 * 3600),
    /** Plutonium-238, 87.7 years. */
    PU238(87.7 * 365.25 * 24 * 3600);

    /** Half-life in seconds. */
    public final double halfLifeSeconds;

    Isotope(double halfLifeSeconds) {
        this.halfLifeSeconds = halfLifeSeconds;
    }

    /** Remaining activity fraction after {@code ageSeconds}. */
    public double decayFactor(double ageSeconds) {
        if (ageSeconds <= 0 || Double.isInfinite(halfLifeSeconds)) {
            return 1.0;
        }
        return Math.pow(2.0, -ageSeconds / halfLifeSeconds);
    }
}
