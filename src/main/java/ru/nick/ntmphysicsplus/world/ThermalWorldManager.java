package ru.nick.ntmphysicsplus.world;

import net.minecraft.block.Block;
import net.minecraft.block.BlockFire;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import ru.nick.ntmphysicsplus.block.ModBlocks;
import ru.nick.ntmphysicsplus.item.ItemThermalScanner;
import ru.nick.ntmphysicsplus.net.PacketThermalSync;
import ru.nick.ntmphysicsplus.net.PhysicsPlusNetwork;
import ru.nick.ntmphysicsplus.thermal.MaterialRegistry;
import ru.nick.ntmphysicsplus.thermal.ThermalGrid;
import ru.nick.ntmphysicsplus.thermal.ThermalSolver;
import ru.nick.ntmphysicsplus.tile.TileHeatSource;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Server-side driver of the thermal engine.
 * <p>
 * v1: for every player with an active thermal scanner, keeps a sparse grid zone
 * around the player fed from world blocks, steps the solver on the server thread
 * twice per second (small zones — measured budget is a few ms per step) and syncs
 * block temperatures to the client. The engine API itself is snapshot/delta based
 * and thread-safe by design; a worker-thread scheduler will replace the inline
 * stepping when zones grow.
 */
public final class ThermalWorldManager {

    private static final int ZONE_RADIUS = 6;          // blocks around the player (scanner)
    private static final int MICRO_RADIUS = 1;         // HUD-only micro zone (no scanner)
    private static final int STEP_TICKS = 10;          // 0.5 s real = 0.5 s model time
    private static final int REBUILD_TICKS = 100;      // material refresh period
    private static final double REBUILD_DISTANCE = 2.0; // blocks
    private static final double STEP_DT = STEP_TICKS / 20.0;

    private static final Map<UUID, Session> SESSIONS = new HashMap<>();
    private static final Set<UUID> ONLINE = new HashSet<>();
    private static int tickCounter;
    private static int batchCounter;

    private ThermalWorldManager() {
    }

    private static final class Session {
        final UUID playerId;
        ThermalGrid grid;
        final ThermalSolver solver = new ThermalSolver();
        int centerX, centerY, centerZ;
        int age;
        boolean fullZone;

        Session(UUID playerId) {
            this.playerId = playerId;
        }

        int radius() {
            return fullZone ? ZONE_RADIUS : MICRO_RADIUS;
        }
    }

    public static void serverTick() {
        // master switch (config/ntmphysicsplus.cfg): thermal engine disabled
        if (!ru.nick.ntmphysicsplus.PhysicsPlusConfig.thermalEngineEnabled) {
            return;
        }
        tickCounter++;
        if (tickCounter % STEP_TICKS != 0) {
            return;
        }
        if (FMLCommonHandler.instance().getMinecraftServerInstance() == null) {
            return;
        }
        for (World world : FMLCommonHandler.instance().getMinecraftServerInstance().worlds) {
            for (EntityPlayer player : world.playerEntities) {
                if (!(player instanceof EntityPlayerMP)) {
                    continue;
                }
                ONLINE.add(player.getUniqueID());
                stepPlayer(world, (EntityPlayerMP) player);
            }
        }
        SESSIONS.keySet().retainAll(ONLINE);
        ONLINE.clear();
    }

    private static boolean isScanning(EntityPlayer player) {
        return ItemThermalScanner.isActive(player.getHeldItemMainhand())
                || ItemThermalScanner.isActive(player.getHeldItemOffhand());
    }

    private static void stepPlayer(World world, EntityPlayerMP player) {
        Session s = SESSIONS.get(player.getUniqueID());
        boolean scanning = isScanning(player);
        if (s == null) {
            s = new Session(player.getUniqueID());
            s.fullZone = scanning;
            SESSIONS.put(s.playerId, s);
            buildZone(s, world, player.getPosition());
            return;
        }
        s.age++;
        if (s.fullZone != scanning) {
            // scanner raised or lowered: switch zone size
            s.fullZone = scanning;
            buildZone(s, world, player.getPosition());
            s.age = 0;
        }
        BlockPos pos = player.getPosition();
        double distSq = (pos.getX() - s.centerX) * (pos.getX() - s.centerX)
                + (pos.getY() - s.centerY) * (pos.getY() - s.centerY)
                + (pos.getZ() - s.centerZ) * (pos.getZ() - s.centerZ);
        if (s.grid == null || distSq > REBUILD_DISTANCE * REBUILD_DISTANCE
                || s.age * STEP_TICKS >= REBUILD_TICKS) {
            buildZone(s, world, pos);
            s.age = 0;
        }
        applySourceClamps(s, world, pos);
        s.solver.step(s.grid, STEP_DT);
        applySourceClamps(s, world, pos);
        sync(player, s);
    }

    private static void buildZone(Session s, World world, BlockPos center) {
        ThermalGrid old = s.grid;
        s.grid = new ThermalGrid(new MaterialRegistry());
        s.grid.setEnvTemperature(15.0);
        s.grid.sleepAfterQuietSteps = 0;
        s.centerX = center.getX();
        s.centerY = center.getY();
        s.centerZ = center.getZ();
        final int radius = s.radius();

        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int bx = center.getX() - radius; bx <= center.getX() + radius; bx++) {
            for (int by = center.getY() - radius; by <= center.getY() + radius; by++) {
                for (int bz = center.getZ() - radius; bz <= center.getZ() + radius; bz++) {
                    pos.setPos(bx, by, bz);
                    if (!world.isBlockLoaded(pos)) {
                        continue;
                    }
                    IBlockState state = world.getBlockState(pos);
                    Block block = state.getBlock();
                    int matId = MaterialsMapper.idFor(block);
                    if (matId == MaterialRegistry.AIR && block instanceof BlockFire) {
                        matId = MaterialRegistry.AIR;
                    }
                    for (int dx = 0; dx < 2; dx++) {
                        for (int dy = 0; dy < 2; dy++) {
                            for (int dz = 0; dz < 2; dz++) {
                                s.grid.addCell(bx * 2 + dx, by * 2 + dy, bz * 2 + dz, matId);
                            }
                        }
                    }
                    if (block == Blocks.FIRE) {
                        for (int dx = 0; dx < 2; dx++) {
                            for (int dy = 0; dy < 2; dy++) {
                                for (int dz = 0; dz < 2; dz++) {
                                    s.grid.setSource(bx * 2 + dx, by * 2 + dy, bz * 2 + dz, 1500.0);
                                }
                            }
                        }
                    }
                }
            }
        }
        s.grid.rebuildConductances();
        if (old != null) {
            // keep accumulated heat across zone rebuilds
            final ThermalGrid target = s.grid;
            old.forEachCell(new ThermalGrid.CellConsumer() {
                @Override
                public void accept(int cx, int cy, int cz, double temperature) {
                    target.setTemperature(cx, cy, cz, temperature);
                    if (old.hasSkin(cx, cy, cz) && target.hasSkin(cx, cy, cz)) {
                        target.setSkinTemperature(cx, cy, cz, old.getSkinTemperature(cx, cy, cz));
                    }
                }
            });
        }
    }

    /** Fire/lava behave as hot Dirichlet sources so the scanner shows a hot spot. */
    private static void applySourceClamps(Session s, World world, BlockPos center) {
        final int radius = s.radius();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int bx = center.getX() - radius; bx <= center.getX() + radius; bx++) {
            for (int by = center.getY() - radius; by <= center.getY() + radius; by++) {
                for (int bz = center.getZ() - radius; bz <= center.getZ() + radius; bz++) {
                    pos.setPos(bx, by, bz);
                    if (!world.isBlockLoaded(pos)) {
                        continue;
                    }
                    Block block = world.getBlockState(pos).getBlock();
                    if (block == ModBlocks.HEAT_SOURCE) {
                        // thermostat source/sink: cells pinned to the configured temperature
                        TileEntity te = world.getTileEntity(pos);
                        if (te instanceof TileHeatSource) {
                            double target = ((TileHeatSource) te).getTemperature();
                            for (int dx = 0; dx < 2; dx++) {
                                for (int dy = 0; dy < 2; dy++) {
                                    for (int dz = 0; dz < 2; dz++) {
                                        int cx = bx * 2 + dx, cy = by * 2 + dy, cz = bz * 2 + dz;
                                        s.grid.setTemperature(cx, cy, cz, target);
                                        if (s.grid.hasSkin(cx, cy, cz)) {
                                            s.grid.setSkinTemperature(cx, cy, cz, target);
                                        }
                                    }
                                }
                            }
                        }
                        continue;
                    }
                    double clampT = Double.NaN;
                    if (block == Blocks.FIRE) {
                        clampT = 350.0;
                    } else if (block == Blocks.FLOWING_LAVA || block == Blocks.LAVA) {
                        clampT = 1100.0;
                    }
                    if (!Double.isNaN(clampT)) {
                        for (int dx = 0; dx < 2; dx++) {
                            for (int dy = 0; dy < 2; dy++) {
                                for (int dz = 0; dz < 2; dz++) {
                                    int cx = bx * 2 + dx, cy = by * 2 + dy, cz = bz * 2 + dz;
                                    if (s.grid.getTemperature(cx, cy, cz) < clampT) {
                                        s.grid.setTemperature(cx, cy, cz, clampT);
                                    }
                                    if (s.grid.hasSkin(cx, cy, cz)
                                            && s.grid.getSkinTemperature(cx, cy, cz) < clampT) {
                                        s.grid.setSkinTemperature(cx, cy, cz, clampT);
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private static void sync(EntityPlayerMP player, Session s) {
        BlockPos pp = player.getPosition();
        if (!isScanning(player)) {
            // compact sync: just the block the player stands in (HUD readout)
            double t = blockTemperature(s, pp.getX(), pp.getY(), pp.getZ());
            PhysicsPlusNetwork.CHANNEL.sendTo(new PacketThermalSync(batchCounter++,
                    new long[] { pp.toLong() }, new float[] { (float) t }), player);
            return;
        }
        int r = s.radius();
        int count = (2 * r + 1) * (2 * r + 1) * (2 * r + 1);
        long[] packed = new long[count];
        float[] temps = new float[count];
        int n = 0;
        for (int bx = s.centerX - r; bx <= s.centerX + r; bx++) {
            for (int by = s.centerY - r; by <= s.centerY + r; by++) {
                for (int bz = s.centerZ - r; bz <= s.centerZ + r; bz++) {
                    double t = blockTemperature(s, bx, by, bz);
                    packed[n] = new BlockPos(bx, by, bz).toLong();
                    temps[n] = (float) t;
                    n++;
                }
            }
        }
        PhysicsPlusNetwork.CHANNEL.sendTo(new PacketThermalSync(batchCounter++, packed, temps), player);
    }

    /** Hottest sub-cell of a block (core or skin) — what a scanner would read. */
    private static double blockTemperature(Session s, int bx, int by, int bz) {
        double t = Double.NEGATIVE_INFINITY;
        for (int dx = 0; dx < 2; dx++) {
            for (int dy = 0; dy < 2; dy++) {
                for (int dz = 0; dz < 2; dz++) {
                    int cx = bx * 2 + dx, cy = by * 2 + dy, cz = bz * 2 + dz;
                    double v = s.grid.getTemperature(cx, cy, cz);
                    if (s.grid.hasSkin(cx, cy, cz)) {
                        v = Math.max(v, s.grid.getSkinTemperature(cx, cy, cz));
                    }
                    if (v > t) {
                        t = v;
                    }
                }
            }
        }
        return t == Double.NEGATIVE_INFINITY ? s.grid.envTemperature() : t;
    }
}
