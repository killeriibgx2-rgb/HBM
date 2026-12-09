package ru.nick.ntmphysicsplus.client;

/** Client-side mirror of the player's radiation readout (HUD). */
public final class ClientRadiationCache {

    private static volatile float rate;
    private static volatile float dose;
    private static volatile boolean hasData;

    private ClientRadiationCache() {
    }

    public static void set(float rateIn, float doseIn) {
        rate = rateIn;
        dose = doseIn;
        hasData = true;
    }

    public static void clear() {
        rate = 0.0f;
        dose = 0.0f;
        hasData = false;
    }

    public static boolean hasData() {
        return hasData;
    }

    /** Dose rate at the player, rad/s. */
    public static float rate() {
        return rate;
    }

    /** Accumulated dose, rad. */
    public static float dose() {
        return dose;
    }
}
