package ru.nick.ntmphysicsplus.net;

import io.netty.buffer.ByteBuf;
import net.minecraft.block.state.IBlockState;
import net.minecraft.network.PacketBuffer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import ru.nick.ntmphysicsplus.tile.TileHeatSource;

/** Client → server: new emitted temperature for a heat source block. */
public class PacketHeatSourceConfig implements IMessage {

    private BlockPos pos;
    private double temperature;

    public PacketHeatSourceConfig() {
    }

    public PacketHeatSourceConfig(BlockPos pos, double temperature) {
        this.pos = pos;
        this.temperature = temperature;
    }

    @Override
    public void toBytes(ByteBuf buf) {
        PacketBuffer pb = new PacketBuffer(buf);
        pb.writeLong(pos.toLong());
        pb.writeDouble(temperature);
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        PacketBuffer pb = new PacketBuffer(buf);
        pos = BlockPos.fromLong(pb.readLong());
        temperature = pb.readDouble();
    }

    public static class Handler implements IMessageHandler<PacketHeatSourceConfig, IMessage> {
        @Override
        public IMessage onMessage(final PacketHeatSourceConfig msg, final MessageContext ctx) {
            ((WorldServer) ctx.getServerHandler().player.world).addScheduledTask(new Runnable() {
                @Override
                public void run() {
                    WorldServer world = (WorldServer) ctx.getServerHandler().player.world;
                    TileEntity te = world.getTileEntity(msg.pos);
                    if (te instanceof TileHeatSource) {
                        ((TileHeatSource) te).setTemperature(msg.temperature);
                        te.markDirty();
                        IBlockState state = world.getBlockState(msg.pos);
                        world.notifyBlockUpdate(msg.pos, state, state, 3);
                    }
                }
            });
            return null;
        }
    }
}
