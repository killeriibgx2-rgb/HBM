package ru.nick.ntmphysicsplus.net;

import io.netty.buffer.ByteBuf;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import ru.nick.ntmphysicsplus.client.ClientRadiationCache;

/** Server → client: current dose rate and accumulated dose at the player. */
public class PacketRadiationSync implements IMessage {

    private float rate;
    private float dose;

    public PacketRadiationSync() {
    }

    public PacketRadiationSync(float rate, float dose) {
        this.rate = rate;
        this.dose = dose;
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeFloat(rate);
        buf.writeFloat(dose);
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        rate = buf.readFloat();
        dose = buf.readFloat();
    }

    public static class Handler implements IMessageHandler<PacketRadiationSync, IMessage> {
        @Override
        public IMessage onMessage(PacketRadiationSync msg, MessageContext ctx) {
            ClientRadiationCache.set(msg.rate, msg.dose);
            return null;
        }
    }
}
