package ru.nick.ntmphysicsplus.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import org.lwjgl.opengl.GL11;
import ru.nick.ntmphysicsplus.Tags;
import ru.nick.ntmphysicsplus.item.ItemThermalScanner;
import ru.nick.ntmphysicsplus.thermal.TemperatureColors;

import java.util.Map;

/**
 * Scanner overlay: outlines every known block around the player with a
 * temperature colour (blue &lt; 0 °C, grey = 0, red &gt; 0, intensity by degrees).
 */
@Mod.EventBusSubscriber(modid = Tags.MODID, value = Side.CLIENT)
public final class ThermalOverlayRenderer {

    private ThermalOverlayRenderer() {
    }

    @SubscribeEvent
    public static void onRenderWorldLast(RenderWorldLastEvent event) {
        if (!ru.nick.ntmphysicsplus.PhysicsPlusConfig.thermalEngineEnabled) {
            return;
        }
        Minecraft mc = Minecraft.getMinecraft();
        EntityPlayer player = mc.player;
        if (player == null || ClientThermalCache.entries().isEmpty()) {
            return;
        }
        if (!isScanning(player)) {
            return;
        }

        double px = player.lastTickPosX + (player.posX - player.lastTickPosX) * event.getPartialTicks();
        double py = player.lastTickPosY + (player.posY - player.lastTickPosY) * event.getPartialTicks();
        double pz = player.lastTickPosZ + (player.posZ - player.lastTickPosZ) * event.getPartialTicks();

        GlStateManager.pushMatrix();
        GlStateManager.disableTexture2D();
        GlStateManager.disableLighting();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA,
                GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA,
                GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
        GlStateManager.glLineWidth(1.5F);

        Tessellator tess = Tessellator.getInstance();
        BufferBuilder buf = tess.getBuffer();
        buf.begin(GL11.GL_LINES, DefaultVertexFormats.POSITION_COLOR);

        for (Map.Entry<Long, Float> entry : ClientThermalCache.entries().entrySet()) {
            BlockPos pos = BlockPos.fromLong(entry.getKey());
            double dx = pos.getX() + 0.5 - px;
            double dy = pos.getY() + 0.5 - py;
            double dz = pos.getZ() + 0.5 - pz;
            if (dx * dx + dy * dy + dz * dz > 256.0) {
                continue;
            }
            int rgb = TemperatureColors.rgbFor(entry.getValue());
            float r = ((rgb >> 16) & 0xFF) / 255.0F;
            float g = ((rgb >> 8) & 0xFF) / 255.0F;
            float b = (rgb & 0xFF) / 255.0F;
            drawBox(buf, pos.getX() - px, pos.getY() - py, pos.getZ() - pz, r, g, b, 0.45F);
        }

        tess.draw();
        GlStateManager.glLineWidth(1.0F);
        GlStateManager.disableBlend();
        GlStateManager.enableLighting();
        GlStateManager.enableTexture2D();
        GlStateManager.popMatrix();
    }

    private static boolean isScanning(EntityPlayer player) {
        for (EnumHand hand : EnumHand.values()) {
            ItemStack stack = player.getHeldItem(hand);
            if (!stack.isEmpty() && stack.getItem() instanceof ItemThermalScanner
                    && ItemThermalScanner.isActive(stack)) {
                return true;
            }
        }
        return false;
    }

    private static void drawBox(BufferBuilder buf, double x, double y, double z,
                                float r, float g, float b, float a) {
        double x1 = x + 1.0, y1 = y + 1.0, z1 = z + 1.0;
        // bottom
        line(buf, x, y, z, x1, y, z, r, g, b, a);
        line(buf, x1, y, z, x1, y, z1, r, g, b, a);
        line(buf, x1, y, z1, x, y, z1, r, g, b, a);
        line(buf, x, y, z1, x, y, z, r, g, b, a);
        // top
        line(buf, x, y1, z, x1, y1, z, r, g, b, a);
        line(buf, x1, y1, z, x1, y1, z1, r, g, b, a);
        line(buf, x1, y1, z1, x, y1, z1, r, g, b, a);
        line(buf, x, y1, z1, x, y1, z, r, g, b, a);
        // verticals
        line(buf, x, y, z, x, y1, z, r, g, b, a);
        line(buf, x1, y, z, x1, y1, z, r, g, b, a);
        line(buf, x1, y, z1, x1, y1, z1, r, g, b, a);
        line(buf, x, y, z1, x, y1, z1, r, g, b, a);
    }

    private static void line(BufferBuilder buf, double x1, double y1, double z1,
                             double x2, double y2, double z2, float r, float g, float b, float a) {
        buf.pos(x1, y1, z1).color(r, g, b, a).endVertex();
        buf.pos(x2, y2, z2).color(r, g, b, a).endVertex();
    }
}
