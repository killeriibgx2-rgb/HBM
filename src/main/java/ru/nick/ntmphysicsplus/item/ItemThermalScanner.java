package ru.nick.ntmphysicsplus.item;

import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.world.World;
import net.minecraft.entity.player.EntityPlayer;

/**
 * Thermal scanner: right-click toggles a live temperature overlay of all
 * blocks around the player (colour scale: blue below 0 °C, grey at 0, red above).
 * No art asset — placeholder texture only.
 */
public class ItemThermalScanner extends Item {

    private static final String TAG_ACTIVE = "active";

    public ItemThermalScanner() {
        setMaxStackSize(1);
    }

    public static boolean isActive(ItemStack stack) {
        return stack.hasTagCompound() && stack.getTagCompound().getBoolean(TAG_ACTIVE);
    }

    @Override
    public ActionResult<ItemStack> onItemRightClick(World world, EntityPlayer player, EnumHand hand) {
        ItemStack stack = player.getHeldItem(hand);
        if (!world.isRemote) {
            boolean active = !isActive(stack);
            if (!stack.hasTagCompound()) {
                stack.setTagCompound(new net.minecraft.nbt.NBTTagCompound());
            }
            stack.getTagCompound().setBoolean(TAG_ACTIVE, active);
            player.sendStatusMessage(new TextComponentString(
                    active ? "Thermal scan: ON" : "Thermal scan: OFF"), true);
        }
        return new ActionResult<>(net.minecraft.util.EnumActionResult.SUCCESS, stack);
    }
}
