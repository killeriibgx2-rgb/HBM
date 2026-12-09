package ru.nick.ntmphysicsplus.radiation;

import net.minecraft.block.Block;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.CapabilityItemHandler;
import ru.nick.ntmphysicsplus.radiation.core.Isotope;
import ru.nick.ntmphysicsplus.radiation.core.RadSource;
import ru.nick.ntmphysicsplus.radiation.core.RadiationField;
import ru.nick.ntmphysicsplus.radiation.core.SigmaSampler;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Server-side driver of the radiation field (pilot).
 * <p>
 * Sources are generic: every block/item with radiation in the HBM hazard
 * registry emits into the field — placed blocks, dropped items, container
 * contents and the player's own inventory (the "hot pocket" case). Dose rate
 * at the player is the source superposition with material attenuation along
 * the line of sight; the accumulated dose is stored in persistent player NBT.
 */
public final class RadiationManager {

    /** (rad/s)·m² per HBM hazard-registry rad unit (calibrated: yellow barrel ≈ 3 rad/s at 1 m). */
    public static final double RATE_PER_HBM_UNIT = 0.25;
    private static final int SCAN_RADIUS = 16;
    private static final int SCAN_TICKS = 40;   // source rescan period, 2 s
    private static final int STEP_TICKS = 10;    // dose integration period, 0.5 s
    private static final double STEP_DT = STEP_TICKS / 20.0;
    private static final String DOSE_KEY = "ntmphysicsplus_dose";

    private static final Map<UUID, RadSession> SESSIONS = new HashMap<>();
    private static final Set<UUID> ONLINE = new HashSet<>();
    private static int tickCounter;

    /**
     * True when the patched HBM (with the in-tree radiation field) is present.
     * In that case the addon's pilot radiation system stays off so only one
     * system runs: the patched one, feeding HBM's native geiger/dose readouts.
     */
    public static final boolean PATCHED_HBM = detectPatchedHbm();

    private static boolean detectPatchedHbm() {
        try {
            Class.forName("com.hbm.handler.radiation.FieldManager", false,
                    RadiationManager.class.getClassLoader());
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    private RadiationManager() {
    }

    private static final class RadSession {
        final List<RadSource> sources = new ArrayList<>();
        double dose;
        boolean scanned;
    }

    public static void serverTick() {
        if (PATCHED_HBM) {
            return; // patched HBM runs the radiation system natively
        }
        tickCounter++;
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

    private static void stepPlayer(World world, EntityPlayerMP player) {
        RadSession s = SESSIONS.get(player.getUniqueID());
        if (s == null) {
            s = new RadSession();
            SESSIONS.put(player.getUniqueID(), s);
        }
        if (!s.scanned || tickCounter % SCAN_TICKS == 0) {
            scanSources(s, world, player);
            s.scanned = true;
        }
        if (tickCounter % STEP_TICKS != 0) {
            return;
        }
        double nowSeconds = world.getTotalWorldTime() / 20.0;
        SigmaSampler sigma = new WorldSigmaSampler(world);
        double rate = RadiationField.doseRateAt(
                player.posX, player.posY + 1.0, player.posZ, s.sources, sigma, nowSeconds);
        s.dose += rate * STEP_DT;
        player.getEntityData().setDouble(DOSE_KEY, s.dose);
    }

    /** Rebuilds the source list around the player from blocks, drops, containers and the inventory. */
    private static void scanSources(RadSession s, World world, EntityPlayer player) {
        s.sources.clear();
        BlockPos center = player.getPosition();
        Map<Block, Double> blockCache = new HashMap<>();

        // placed blocks
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = center.getX() - SCAN_RADIUS; x <= center.getX() + SCAN_RADIUS; x++) {
            for (int y = center.getY() - SCAN_RADIUS; y <= center.getY() + SCAN_RADIUS; y++) {
                for (int z = center.getZ() - SCAN_RADIUS; z <= center.getZ() + SCAN_RADIUS; z++) {
                    pos.setPos(x, y, z);
                    if (!world.isBlockLoaded(pos)) {
                        continue;
                    }
                    Block block = world.getBlockState(pos).getBlock();
                    Double cached = blockCache.get(block);
                    if (cached == null) {
                        cached = hbmRate(block);
                        blockCache.put(block, cached);
                    }
                    if (cached > 0.0) {
                        s.sources.add(new RadSource(x + 0.5, y + 0.5, z + 0.5,
                                cached, Isotope.CONSTANT, -1));
                    }
                }
            }
        }

        double limitSq = (double) SCAN_RADIUS * SCAN_RADIUS;

        // dropped items
        for (Object entity : world.loadedEntityList) {
            if (!(entity instanceof EntityItem)) {
                continue;
            }
            EntityItem item = (EntityItem) entity;
            double dx = item.posX - center.getX(), dy = item.posY - center.getY(), dz = item.posZ - center.getZ();
            if (dx * dx + dy * dy + dz * dz > limitSq) {
                continue;
            }
            double strength = stackRate(item.getItem());
            if (strength > 0.0) {
                s.sources.add(new RadSource(item.posX, item.posY, item.posZ,
                        strength, Isotope.CONSTANT, -1));
            }
        }

        // containers (chests, barrels, machines with inventories)
        for (TileEntity te : world.loadedTileEntityList) {
            BlockPos p = te.getPos();
            double dx = p.getX() + 0.5 - center.getX(), dy = p.getY() + 0.5 - center.getY(), dz = p.getZ() + 0.5 - center.getZ();
            if (dx * dx + dy * dy + dz * dz > limitSq) {
                continue;
            }
            double strength = containerRate(te);
            if (strength > 0.0) {
                s.sources.add(new RadSource(p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5,
                        strength, Isotope.CONSTANT, -1));
            }
        }

        // the player's own inventory — the "hot pocket" case
        double own = 0.0;
        for (ItemStack stack : player.inventory.mainInventory) {
            own += stackRate(stack);
        }
        for (ItemStack stack : player.inventory.armorInventory) {
            own += stackRate(stack);
        }
        for (ItemStack stack : player.inventory.offHandInventory) {
            own += stackRate(stack);
        }
        if (own > 0.0) {
            s.sources.add(new RadSource(player.posX, player.posY + 1.0, player.posZ,
                    own, Isotope.CONSTANT, -1));
        }
    }

    private static double containerRate(TileEntity te) {
        double sum = 0.0;
        IItemHandler handler = te.hasCapability(CapabilityItemHandler.ITEM_HANDLER_CAPABILITY, null)
                ? te.getCapability(CapabilityItemHandler.ITEM_HANDLER_CAPABILITY, null)
                : null;
        if (handler != null) {
            for (int slot = 0; slot < handler.getSlots(); slot++) {
                sum += stackRate(handler.getStackInSlot(slot));
            }
            return sum;
        }
        if (te instanceof IInventory) {
            IInventory inv = (IInventory) te;
            for (int slot = 0; slot < inv.getSizeInventory(); slot++) {
                sum += stackRate(inv.getStackInSlot(slot));
            }
        }
        return sum;
    }

    /** Source strength of one stack, (rad/s)·m², from the HBM hazard registry. */
    private static double stackRate(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return 0.0;
        }
        return com.hbm.hazard.HazardSystem.getRawRadsFromStack(stack) * RATE_PER_HBM_UNIT;
    }

    /** Source strength of a placed block, (rad/s)·m², from the HBM hazard registry. */
    private static double hbmRate(Block block) {
        return com.hbm.hazard.HazardSystem.getRawRadsFromBlock(block) * RATE_PER_HBM_UNIT;
    }

    /** Attenuation sampler over world blocks via the shared materials mapper. */
    private static final class WorldSigmaSampler implements SigmaSampler {
        private final World world;

        WorldSigmaSampler(World world) {
            this.world = world;
        }

        @Override
        public double sigma(double x, double y, double z) {
            BlockPos pos = new BlockPos(x, y, z);
            if (!world.isBlockLoaded(pos)) {
                return 0.0;
            }
            int matId = ru.nick.ntmphysicsplus.world.MaterialsMapper.idFor(world.getBlockState(pos).getBlock());
            return RadMaterials.sigma(matId);
        }
    }
}
