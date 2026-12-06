package ru.nick.ntmphysicsplus.item;

import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

/** All mod items. */
public final class ModItems {

    public static final CreativeTabs TAB = new CreativeTabs("ntmphysicsplus") {
        @Override
        public ItemStack createIcon() {
            return new ItemStack(THERMAL_SCANNER);
        }
    };

    public static final Item THERMAL_SCANNER = new ItemThermalScanner()
            .setRegistryName("ntmphysicsplus", "thermal_scanner")
            .setTranslationKey("ntmphysicsplus.thermal_scanner")
            .setCreativeTab(TAB);

    private ModItems() {
    }
}
