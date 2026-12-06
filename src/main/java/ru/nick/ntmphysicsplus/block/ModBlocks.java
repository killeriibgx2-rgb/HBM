package ru.nick.ntmphysicsplus.block;

import net.minecraft.block.Block;
import ru.nick.ntmphysicsplus.item.ModItems;

/** All mod blocks. */
public final class ModBlocks {

    public static final Block HEAT_SOURCE = new BlockHeatSource()
            .setRegistryName("ntmphysicsplus", "heat_source")
            .setTranslationKey("ntmphysicsplus.heat_source")
            .setCreativeTab(ModItems.TAB);

    private ModBlocks() {
    }
}
