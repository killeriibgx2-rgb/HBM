package ru.nick.ntmphysicsplus.net;

import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import net.minecraftforge.fml.relauncher.Side;

/** Network channel of the addon. */
public final class PhysicsPlusNetwork {

    public static final SimpleNetworkWrapper CHANNEL =
            new SimpleNetworkWrapper("ntmphysicsplus");

    private PhysicsPlusNetwork() {
    }

    public static void init() {
        CHANNEL.registerMessage(PacketThermalSync.Handler.class, PacketThermalSync.class, 0, Side.CLIENT);
        CHANNEL.registerMessage(PacketHeatSourceConfig.Handler.class, PacketHeatSourceConfig.class, 1, Side.SERVER);
        CHANNEL.registerMessage(PacketRadiationSync.Handler.class, PacketRadiationSync.class, 2, Side.CLIENT);
    }
}
