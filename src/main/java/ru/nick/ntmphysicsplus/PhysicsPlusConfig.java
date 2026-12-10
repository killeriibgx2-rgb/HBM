package ru.nick.ntmphysicsplus;

import net.minecraftforge.common.config.Configuration;

import java.io.File;

/**
 * Addon runtime configuration. Plain Forge {@link Configuration} on purpose —
 * no annotation scanning to get wrong inside the merged single-jar tree.
 */
public final class PhysicsPlusConfig {

    /**
     * Thermal engine master switch (temporary kill switch). When off, no heat
     * zones are built, no solver steps run and the overlay stays dark — blocks,
     * items and saved data are untouched, so the engine can be re-enabled by
     * flipping this flag in {@code config/ntmphysicsplus.cfg}.
     */
    public static boolean thermalEngineEnabled = false;

    private PhysicsPlusConfig() {
    }

    public static void load(File file) {
        Configuration cfg = new Configuration(file);
        thermalEngineEnabled = cfg.getBoolean(
                "thermalEngineEnabled",
                Configuration.CATEGORY_GENERAL,
                false,
                "Thermal engine master switch. Off (default for now) = the thermal solver does not run at all; on = normal heat physics.");
        if (cfg.hasChanged()) {
            cfg.save();
        }
    }
}
