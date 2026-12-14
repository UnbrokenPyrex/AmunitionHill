package com.tacztycoon.client;

import com.tacztycoon.config.TycoonConfig;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.IGuiOverlay;

/** On a horde day: "HORDE NIGHT 3 TONIGHT - 4 waves" and the time left until dusk, at the top of the screen. */
public class HordeHud implements IGuiOverlay {
    @Override
    public void render(ForgeGui gui, GuiGraphics graphics, float partialTick, int screenWidth, int screenHeight) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.level == null || mc.player == null || !TycoonConfig.CLIENT.hordeCountdown.get()
                || mc.level.dimension() != Level.OVERWORLD || ClientData.nextHordeDay() < 0) {
            return;
        }
        long t = mc.level.getDayTime();
        long tod = t % 24000L;
        if (ClientData.nextHordeDay() != t / 24000L || tod >= 13000L) {
            return;
        }
        int secs = (int) ((13000L - tod) / 20L);
        Font font = mc.font;
        Component title = Component.translatable("hud.tacztycoon.horde_tonight", ClientData.hordeNumber(), ClientData.hordeWaves())
                .withStyle(ChatFormatting.BOLD);
        Component sub = Component.translatable("hud.tacztycoon.horde_dusk_in", String.format("%d:%02d", secs / 60, secs % 60));
        // the last minute pulses
        float pulse = secs < 60 ? 0.6F + 0.4F * Mth.sin((mc.level.getGameTime() + partialTick) * 0.3F) : 1.0F;
        int red = 0xFF000000 | ((int) (0xE0 * pulse) << 16) | ((int) (0x30 * pulse) << 8) | (int) (0x30 * pulse);
        int y = 4;
        graphics.drawString(font, title, (screenWidth - font.width(title)) / 2, y, red, true);
        graphics.drawString(font, sub, (screenWidth - font.width(sub)) / 2, y + 11, 0xFFE8D8C8, true);
    }
}
