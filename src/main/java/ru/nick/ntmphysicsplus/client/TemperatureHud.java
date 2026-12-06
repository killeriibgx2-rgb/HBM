package ru.nick.ntmphysicsplus.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import ru.nick.ntmphysicsplus.Tags;
import ru.nick.ntmphysicsplus.thermal.TemperatureColors;

import java.util.Locale;

/** Shows the air temperature at the player's feet, right above the hotbar. */
@Mod.EventBusSubscriber(modid = Tags.MODID, value = Side.CLIENT)
public final class TemperatureHud {

    private TemperatureHud() {
    }

    @SubscribeEvent
    public static void onOverlay(RenderGameOverlayEvent.Post event) {
        if (event.getType() != RenderGameOverlayEvent.ElementType.ALL) {
            return;
        }
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.player == null) {
            return;
        }
        Float t = ClientThermalCache.temperatureAt(new BlockPos(mc.player).toLong());
        if (t == null) {
            return;
        }
        String text = String.format(Locale.ROOT, "%.1f \u00b0C", t.doubleValue());
        int color = TemperatureColors.rgbFor(t);
        ScaledResolution res = event.getResolution();
        int x = (res.getScaledWidth() - mc.fontRenderer.getStringWidth(text)) / 2;
        int y = res.getScaledHeight() - 52;
        mc.fontRenderer.drawStringWithShadow(text, x, y, color);
    }
}
