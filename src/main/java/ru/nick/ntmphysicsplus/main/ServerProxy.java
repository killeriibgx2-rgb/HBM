package ru.nick.ntmphysicsplus.main;

import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;

/** Server-side proxy. */
public class ServerProxy {

    public void registerItemRenderer() {
    }

    public void preInit(FMLPreInitializationEvent event) {
    }

    public void init(FMLInitializationEvent event) {
    }

    /** Client-side GUI factory entry; the server never builds screens. */
    public Object createHeatSourceGui(TileEntity tile) {
        return null;
    }
}
