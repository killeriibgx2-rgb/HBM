package ru.nick.ntmphysicsplus.thermal;

/**
 * Registry of thermal materials. Ids are dense ints for SoA storage in bricks.
 * Defaults cover vanilla-like materials plus exact overrides for HBM blocks
 * (armored concrete, lead, steel, RBMK graphite, insulation...).
 */
public final class MaterialRegistry {

    public static final int AIR = 0;
    public static final int CONCRETE = 1;
    public static final int BRICK = 2;
    public static final int STONE = 3;
    public static final int SOIL = 4;
    public static final int SAND = 5;
    public static final int WOOD = 6;
    public static final int WOOL = 7;
    public static final int GLASS = 8;
    public static final int STEEL = 9;
    public static final int COPPER = 10;
    public static final int LEAD = 11;
    public static final int GRAPHITE = 12;
    public static final int WATER = 13;
    public static final int LAVA = 14;
    public static final int OBSIDIAN = 15;
    public static final int ARMO_CONCRETE = 16;
    public static final int INSULATION = 17;

    private static final ThermalMaterial[] DEFAULTS = {
            mat("air", 0.026, 1200.0, 0.0, -200.0, -200.0, true),
            mat("concrete", 1.4, 2.0e6, 0.90, 1200.0, 250.0, false),
            mat("brick", 0.7, 1.5e6, 0.90, 1200.0, 250.0, false),
            mat("stone", 2.0, 2.2e6, 0.90, 1200.0, 300.0, false),
            mat("soil", 1.5, 2.0e6, 0.90, 1200.0, 200.0, false),
            mat("sand", 1.0, 1.8e6, 0.90, 1500.0, 200.0, false),
            mat("wood", 0.12, 0.85e6, 0.90, 300.0, 250.0, false),
            mat("wool", 0.05, 0.13e6, 0.90, 300.0, 200.0, false),
            mat("glass", 1.0, 1.8e6, 0.90, 1200.0, 300.0, false),
            mat("steel", 50.0, 3.6e6, 0.30, 1400.0, 300.0, false),
            mat("copper", 380.0, 3.4e6, 0.10, 1080.0, 300.0, false),
            mat("lead", 35.0, 0.145e6, 0.40, 327.0, 200.0, false),
            mat("graphite", 120.0, 1.6e6, 0.80, 3600.0, 400.0, false),
            mat("water", 0.6, 4.18e6, 0.95, 0.0, -200.0, false),
            mat("lava", 1.5, 2.5e6, 0.85, 1200.0, -200.0, false),
            mat("obsidian", 1.5, 2.0e6, 0.90, 1200.0, 300.0, false),
            mat("armo_concrete", 1.7, 2.2e6, 0.90, 1500.0, 300.0, false),
            mat("insulation", 0.03, 0.20e6, 0.85, 800.0, 250.0, false),
    };

    private ThermalMaterial[] materials;

    public MaterialRegistry() {
        this.materials = DEFAULTS.clone();
    }

    public int count() {
        return materials.length;
    }

    public ThermalMaterial get(int id) {
        return materials[id];
    }

    /** Replaces the material at an existing id (CraftTweaker/GroovyScript style overrides). */
    public void override(int id, ThermalMaterial material) {
        materials[id] = material;
    }

    /** Registers an additional material, returns its id. */
    public int register(ThermalMaterial material) {
        ThermalMaterial[] grown = new ThermalMaterial[materials.length + 1];
        System.arraycopy(materials, 0, grown, 0, materials.length);
        grown[materials.length] = material;
        int id = materials.length;
        materials = grown;
        return id;
    }

    private static ThermalMaterial mat(String name, double k, double rhoCp, double emissivity,
                                       double meltPoint, double ignitePoint, boolean gas) {
        return new ThermalMaterial(name, k, rhoCp, emissivity, meltPoint, ignitePoint, gas);
    }
}
