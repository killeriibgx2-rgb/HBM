package ru.nick.ntmphysicsplus.main;

import net.minecraft.item.Item;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.Mod.EventHandler;
import net.minecraftforge.fml.common.SidedProxy;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPostInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.apache.logging.log4j.Logger;
import ru.nick.ntmphysicsplus.Tags;
import ru.nick.ntmphysicsplus.item.ModItems;
import ru.nick.ntmphysicsplus.net.PhysicsPlusNetwork;
import ru.nick.ntmphysicsplus.world.ThermalWorldManager;

/**
 * NTM Physics+ — thermophysics (and later atmosphere) engine addon for NTM: CE.
 */
@Mod(modid = Tags.MODID, version = Tags.VERSION, name = Tags.MODNAME,
        acceptedMinecraftVersions = "[1.12.2]",
        dependencies = "required-after:hbm@[2.6.1.0,);required-after:mixinbooter@[10.7,)")
@Mod.EventBusSubscriber(modid = Tags.MODID)
public class PhysicsPlusMain {

    @SidedProxy(clientSide = "ru.nick.ntmphysicsplus.main.ClientProxy", serverSide = "ru.nick.ntmphysicsplus.main.ServerProxy")
    public static ServerProxy proxy;

    @Mod.Instance(Tags.MODID)
    public static PhysicsPlusMain instance;

    public static Logger logger;

    @EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        logger = event.getModLog();
        PhysicsPlusNetwork.init();
        logger.info("{} {} loading", Tags.MODNAME, Tags.VERSION);
    }

    @EventHandler
    public void init(FMLInitializationEvent event) {
        proxy.registerItemRenderer();
    }

    @EventHandler
    public void postInit(FMLPostInitializationEvent event) {
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onRegisterItems(RegistryEvent.Register<Item> event) {
        event.getRegistry().register(ModItems.THERMAL_SCANNER);
    }

    @SubscribeEvent
    public static void onServerTick(net.minecraftforge.fml.common.gameevent.TickEvent.ServerTickEvent event) {
        if (event.phase == net.minecraftforge.fml.common.gameevent.TickEvent.Phase.END) {
            ThermalWorldManager.serverTick();
        }
    }
}
