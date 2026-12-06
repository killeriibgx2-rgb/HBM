package ru.nick.ntmphysicsplus.client.gui;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.I18n;
import net.minecraftforge.fml.client.config.GuiSlider;
import ru.nick.ntmphysicsplus.net.PacketHeatSourceConfig;
import ru.nick.ntmphysicsplus.net.PhysicsPlusNetwork;
import ru.nick.ntmphysicsplus.tile.TileHeatSource;

import java.io.IOException;

/** Slider GUI for the heat source block: emitted temperature −200…+1000 °C. */
public class GuiHeatSource extends GuiScreen {

    private final TileHeatSource tile;
    private GuiSlider slider;

    public GuiHeatSource(TileHeatSource tile) {
        this.tile = tile;
    }

    @Override
    public void initGui() {
        buttonList.clear();
        int cx = width / 2;
        slider = new GuiSlider(0, cx - 100, height / 2 - 10, 200, 20,
                "T = ", " \u00b0C", TileHeatSource.MIN, TileHeatSource.MAX,
                tile.getTemperature(), false, true);
        buttonList.add(slider);
        buttonList.add(new GuiButton(1, cx - 40, height / 2 + 25, 80, 20, I18n.format("gui.done")));
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();
        drawCenteredString(fontRenderer, I18n.format("gui.ntmphysicsplus.heat_source"),
                width / 2, height / 2 - 45, 0xFFFFFF);
        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    @Override
    protected void actionPerformed(GuiButton button) throws IOException {
        if (button.id == 1) {
            mc.displayGuiScreen(null);
        }
    }

    @Override
    public void onGuiClosed() {
        if (slider != null) {
            PhysicsPlusNetwork.CHANNEL.sendToServer(
                    new PacketHeatSourceConfig(tile.getPos(), slider.getValue()));
        }
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }
}
