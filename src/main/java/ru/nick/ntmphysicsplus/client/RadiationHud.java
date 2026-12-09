package ru.nick.ntmphysicsplus.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import ru.nick.ntmphysicsplus.Tags;

import java.util.Locale;

/** Radiation readout line above the temperature HUD: dose rate and accumulated dose. */
@Mod.EventBusSubscriber(modid = Tags.MODID, value = Side.CLIENT)
public final class RadiationHud {

    private RadiationHud() {
    }

    @SubscribeEvent
    public static void onOverlay(RenderGameOverlayEvent.Post event) {
        if (event.getType() != RenderGameOverlayEvent.ElementType.ALL) {
            return;
        }
        if (!ClientRadiationCache.hasData()) {
            return;
        }
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.player == null) {
            return;
        }
        float rate = ClientRadiationCache.rate();
        float dose = ClientRadiationCache.dose();
        String text = String.format(Locale.ROOT, "RAD %.2f rad/s  D %.1f rad",
                (double) rate, (double) dose);
        int color = colorFor(rate);
        ScaledResolution res = event.getResolution();
        int x = (res.getScaledWidth() - mc.fontRenderer.getStringWidth(text)) / 2;
        int y = res.getScaledHeight() - 64;
        mc.fontRenderer.drawStringWithShadow(text, x, y, color);
    }

    private static int colorFor(float rate) {
        if (rate < 0.1f) {
            return 0x55FF55;
        }
        if (rate < 1.0f) {
            return 0xFFFF55;
        }
        if (rate < 5.0f) {
            return 0xFFAA00;
        }
        return 0xFF3C14;
    }
}
