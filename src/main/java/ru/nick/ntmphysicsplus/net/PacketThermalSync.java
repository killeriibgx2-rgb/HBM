package ru.nick.ntmphysicsplus.net;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.PacketBuffer;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import ru.nick.ntmphysicsplus.client.ClientThermalCache;

/**
 * Block temperatures around a scanning player. One packet per sync batch:
 * batch id increments so the client replaces stale data.
 */
public class PacketThermalSync implements IMessage {

    private int batchId;
    private long[] packed;
    private float[] temps;

    public PacketThermalSync() {
    }

    public PacketThermalSync(int batchId, long[] packed, float[] temps) {
        this.batchId = batchId;
        this.packed = packed;
        this.temps = temps;
    }

    @Override
    public void toBytes(ByteBuf raw) {
        PacketBuffer buf = new PacketBuffer(raw);
        buf.writeVarInt(batchId);
        buf.writeVarInt(packed.length);
        for (int i = 0; i < packed.length; i++) {
            buf.writeLong(packed[i]);
            buf.writeFloat(temps[i]);
        }
    }

    @Override
    public void fromBytes(ByteBuf raw) {
        PacketBuffer buf = new PacketBuffer(raw);
        batchId = buf.readVarInt();
        int n = buf.readVarInt();
        packed = new long[n];
        temps = new float[n];
        for (int i = 0; i < n; i++) {
            packed[i] = buf.readLong();
            temps[i] = buf.readFloat();
        }
    }

    public static class Handler implements IMessageHandler<PacketThermalSync, IMessage> {
        @Override
        public IMessage onMessage(PacketThermalSync msg, MessageContext ctx) {
            ClientThermalCache.applyBatch(msg.batchId, msg.packed, msg.temps);
            return null;
        }
    }
}
