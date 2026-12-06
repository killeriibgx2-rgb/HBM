package ru.nick.ntmphysicsplus.world;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;

import java.util.Locale;

import ru.nick.ntmphysicsplus.thermal.MaterialRegistry;

/** Maps Minecraft blocks to engine thermal materials. */
public final class MaterialsMapper {

    private MaterialsMapper() {
    }

    public static int idFor(Block block) {
        Material m = block.getDefaultState().getMaterial();
        String name = block.getRegistryName() != null
                ? block.getRegistryName().getPath().toLowerCase(Locale.ROOT)
                : "";

        if (name.equals("heat_source")) {
            return MaterialRegistry.STEEL;
        }
        if (name.contains("concrete")) {
            return name.contains("armo") ? MaterialRegistry.ARMO_CONCRETE : MaterialRegistry.CONCRETE;
        }
        if (name.contains("graphite")) {
            return MaterialRegistry.GRAPHITE;
        }
        if (name.contains("insul")) {
            return MaterialRegistry.INSULATION;
        }
        if (name.contains("lead")) {
            return MaterialRegistry.LEAD;
        }
        if (name.contains("copper")) {
            return MaterialRegistry.COPPER;
        }
        if (name.contains("steel") || name.contains("iron_block") || name.contains("machine")) {
            return MaterialRegistry.STEEL;
        }
        if (name.contains("obsidian") || name.contains("bedrock")) {
            return MaterialRegistry.OBSIDIAN;
        }
        if (name.contains("brick")) {
            return MaterialRegistry.BRICK;
        }

        if (m == Material.LAVA) {
            return MaterialRegistry.LAVA;
        }
        if (m == Material.WATER) {
            return MaterialRegistry.WATER;
        }
        if (m == Material.AIR || m == Material.FIRE) {
            return MaterialRegistry.AIR;
        }
        if (m == Material.WOOD || m == Material.PLANTS || m == Material.LEAVES || m == Material.VINE) {
            return MaterialRegistry.WOOD;
        }
        if (m == Material.CLOTH || name.contains("wool")) {
            return MaterialRegistry.WOOL;
        }
        if (m == Material.GLASS || name.contains("glass")) {
            return MaterialRegistry.GLASS;
        }
        if (m == Material.SAND) {
            return MaterialRegistry.SAND;
        }
        if (m == Material.GROUND || m == Material.GRASS || m == Material.SNOW) {
            return MaterialRegistry.SOIL;
        }
        return MaterialRegistry.STONE;
    }
}
