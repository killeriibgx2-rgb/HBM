package ru.nick.ntmphysicsplus.main;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.network.IGuiHandler;

/** GUI dispatcher; the client screen is created through the sided proxy. */
public class PhysicsPlusGuiHandler implements IGuiHandler {

    @Override
    public Object getServerGuiElement(int id, EntityPlayer player, World world, int x, int y, int z) {
        return null; // slider-only GUI: the value travels through a custom packet
    }

    @Override
    public Object getClientGuiElement(int id, EntityPlayer player, World world, int x, int y, int z) {
        if (id == 0) {
            return PhysicsPlusMain.proxy.createHeatSourceGui(world.getTileEntity(new BlockPos(x, y, z)));
        }
        return null;
    }
}
