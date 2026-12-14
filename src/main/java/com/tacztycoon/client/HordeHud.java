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
    /** Where the boss bars drawn this frame end (FinaleClient tracks it), so the siege text goes under them. */
    static int bossBottom;

    public static void resetBossBottom() {
        bossBottom = 0;
    }

    public static int bossBottomNow() {
        return bossBottom;
    }

    public static void bossBar(int bottom) {
        bossBottom = Math.max(bossBottom, bottom);
    }

    @Override
    public void render(ForgeGui gui, GuiGraphics graphics, float partialTick, int screenWidth, int screenHeight) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.level == null || mc.player == null || mc.level.dimension() != Level.OVERWORLD) {
            return;
        }
        long t = mc.level.getDayTime();
        long tod = t % 24000L;
        if (ClientData.finalePhase() != 0 && ClientData.finaleLz() != null) {
            finale(mc, graphics, screenWidth, tod, partialTick);
            return;
        }
        if (!TycoonConfig.CLIENT.hordeCountdown.get() || ClientData.nextHordeDay() < 0 || ClientData.nextHordeDay() != t / 24000L
                || tod >= 13000L) {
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

    /** Operation Last Stand: the siege's countdown to dawn, or the call to the helicopter, and where the landing zone is. */
    private static void finale(Minecraft mc, GuiGraphics graphics, int screenWidth, long tod, float partialTick) {
        Font font = mc.font;
        net.minecraft.core.BlockPos lz = ClientData.finaleLz();
        double dx = lz.getX() + 0.5 - mc.player.getX();
        double dz = lz.getZ() + 0.5 - mc.player.getZ();
        int dist = (int) Math.round(Math.sqrt(dx * dx + dz * dz));
        String[] dirs = {"N", "NE", "E", "SE", "S", "SW", "W", "NW"};
        double ang = Math.toDegrees(Math.atan2(dx, -dz));
        String dir = dirs[(int) Math.floorMod(Math.round(ang / 45.0), 8)];
        Component where = Component.translatable("hud.tacztycoon.lz", dist, dir);
        Component title;
        Component sub;
        int color;
        if (ClientData.finalePhase() == 1) {
            long left = tod >= 12000L ? Math.max(0L, 23300L - tod) : 0L;
            int secs = (int) (left / 20L);
            title = Component.translatable("hud.tacztycoon.siege").withStyle(ChatFormatting.BOLD);
            sub = Component.translatable("hud.tacztycoon.siege_dawn", String.format("%d:%02d", secs / 60, secs % 60)).append("  ").append(where);
            color = 0xFFE03030;
        } else {
            title = Component.translatable("hud.tacztycoon.evac").withStyle(ChatFormatting.BOLD);
            sub = Component.translatable("hud.tacztycoon.evac_go").append("  ").append(where);
            float pulse = 0.65F + 0.35F * Mth.sin((mc.level.getGameTime() + partialTick) * 0.25F);
            color = 0xFF000000 | ((int) (0xF0 * pulse) << 16) | ((int) (0xC0 * pulse) << 8) | 0x30;
        }
        int y = Math.max(4, bossBottom + 3); // under the wave's boss bar
        graphics.drawString(font, title, (screenWidth - font.width(title)) / 2, y, color, true);
        graphics.drawString(font, sub, (screenWidth - font.width(sub)) / 2, y + 11, 0xFFE8D8C8, true);
    }
}
