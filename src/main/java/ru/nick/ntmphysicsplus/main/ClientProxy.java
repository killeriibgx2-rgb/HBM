package ru.nick.ntmphysicsplus.main;

import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.item.Item;
import net.minecraftforge.client.model.ModelLoader;
import ru.nick.ntmphysicsplus.item.ModItems;

/** Client-side proxy. */
public class ClientProxy extends ServerProxy {

    @Override
    public void registerItemRenderer() {
        register(ModItems.THERMAL_SCANNER);
    }

    private static void register(Item item) {
        ModelLoader.setCustomModelResourceLocation(item, 0,
                new ModelResourceLocation(item.getRegistryName(), "inventory"));
    }
}
