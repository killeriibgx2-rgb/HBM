package ru.nick.ntmphysicsplus.thermal;

/**
 * Maps a temperature to an RGB colour for the thermal scanner overlay.
 * 0 °C → neutral grey, below → blue (saturated at −40 °C),
 * above → red (saturated at +60 °C). Smooth in between, clamped outside.
 */
public final class TemperatureColors {

    /** Neutral colour at 0 °C. */
    public static final int NEUTRAL = 0xAAAAAA;
    /** Fully cold colour at or below this temperature. */
    public static final double COLD_SAT = -40.0;
    /** Fully hot colour at or above this temperature. */
    public static final double HOT_SAT = 60.0;

    private static final int COLD = 0x2050FF;
    private static final int HOT = 0xFF3C14;

    private TemperatureColors() {
    }

    /** Returns 0xRRGGBB for a temperature in °C. */
    public static int rgbFor(double celsius) {
        if (celsius <= COLD_SAT) {
            return COLD;
        }
        if (celsius >= HOT_SAT) {
            return HOT;
        }
        if (celsius < 0.0) {
            double w = celsius / COLD_SAT; // 0 at zero, 1 at cold saturation
            return lerp(NEUTRAL, COLD, w);
        }
        double w = celsius / HOT_SAT;
        return lerp(NEUTRAL, HOT, w);
    }

    private static int lerp(int from, int to, double w) {
        int fr = (from >> 16) & 0xFF, fg = (from >> 8) & 0xFF, fb = from & 0xFF;
        int tr = (to >> 16) & 0xFF, tg = (to >> 8) & 0xFF, tb = to & 0xFF;
        int r = (int) Math.round(fr + (tr - fr) * w);
        int g = (int) Math.round(fg + (tg - fg) * w);
        int b = (int) Math.round(fb + (tb - fb) * w);
        return (r << 16) | (g << 8) | b;
    }
}
