package ru.nick.ntmphysicsplus.thermal;

/**
 * Thermal properties of a material.
 * <ul>
 *   <li>{@code k} — thermal conductivity, W/(m·K)</li>
 *   <li>{@code rhoCp} — volumetric heat capacity, J/(m³·K)</li>
 *   <li>{@code emissivity} — surface emissivity for radiation (0 disables)</li>
 * </ul>
 */
public final class ThermalMaterial {

    public final String name;
    /** Thermal conductivity, W/(m·K). */
    public final double k;
    /** Volumetric heat capacity, J/(m³·K). */
    public final double rhoCp;
    /** Surface emissivity (0..1), 0 = radiatively inert. */
    public final double emissivity;
    /** Melting point, °C (gameplay). */
    public final double meltPoint;
    /** Ignition temperature, °C (gameplay). */
    public final double ignitePoint;
    /** True for gases (enables buoyant mixing). */
    public final boolean gas;

    public ThermalMaterial(String name, double k, double rhoCp, double emissivity,
                           double meltPoint, double ignitePoint, boolean gas) {
        this.name = name;
        this.k = k;
        this.rhoCp = rhoCp;
        this.emissivity = emissivity;
        this.meltPoint = meltPoint;
        this.ignitePoint = ignitePoint;
        this.gas = gas;
    }

    /** Heat capacity of a cell of this material, J/K. */
    public double cellCapacity(double cellSize) {
        return rhoCp * cellSize * cellSize * cellSize;
    }

    @Override
    public String toString() {
        return "ThermalMaterial{" + name + ", k=" + k + ", rhoCp=" + rhoCp + "}";
    }
}
