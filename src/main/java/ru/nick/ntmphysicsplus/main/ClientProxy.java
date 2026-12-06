package ru.nick.ntmphysicsplus.main;

import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.client.model.ModelLoader;
import ru.nick.ntmphysicsplus.block.ModBlocks;
import ru.nick.ntmphysicsplus.client.gui.GuiHeatSource;
import ru.nick.ntmphysicsplus.item.ModItems;
import ru.nick.ntmphysicsplus.tile.TileHeatSource;

/** Client-side proxy. */
public class ClientProxy extends ServerProxy {

    @Override
    public void registerItemRenderer() {
        register(ModItems.THERMAL_SCANNER);
        register(Item.getItemFromBlock(ModBlocks.HEAT_SOURCE));
    }

    @Override
    public Object createHeatSourceGui(TileEntity tile) {
        return tile instanceof TileHeatSource ? new GuiHeatSource((TileHeatSource) tile) : null;
    }

    private static void register(Item item) {
        ModelLoader.setCustomModelResourceLocation(item, 0,
                new ModelResourceLocation(item.getRegistryName(), "inventory"));
    }
}
