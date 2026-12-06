package ru.nick.ntmphysicsplus.tile;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.play.server.SPacketUpdateTileEntity;
import net.minecraft.tileentity.TileEntity;

/**
 * Stores the emitted temperature of the heat source block. Holds data only —
 * no ticking; the thermal engine reads the value from the server side.
 */
public class TileHeatSource extends TileEntity {

    public static final double MIN = -200.0;
    public static final double MAX = 1000.0;

    private double temperature = 20.0;

    public double getTemperature() {
        return temperature;
    }

    public void setTemperature(double t) {
        temperature = t < MIN ? MIN : (t > MAX ? MAX : t);
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound nbt) {
        super.writeToNBT(nbt);
        nbt.setDouble("temp", temperature);
        return nbt;
    }

    @Override
    public void readFromNBT(NBTTagCompound nbt) {
        super.readFromNBT(nbt);
        if (nbt.hasKey("temp")) {
            temperature = nbt.getDouble("temp");
        }
    }

    @Override
    public NBTTagCompound getUpdateTag() {
        return writeToNBT(super.getUpdateTag());
    }

    @Override
    public SPacketUpdateTileEntity getUpdatePacket() {
        return new SPacketUpdateTileEntity(pos, 0, getUpdateTag());
    }

    @Override
    public void onDataPacket(NetworkManager net, SPacketUpdateTileEntity pkt) {
        readFromNBT(pkt.getNbtCompound());
    }
}
