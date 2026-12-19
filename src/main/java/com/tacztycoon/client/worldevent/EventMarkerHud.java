package com.tacztycoon.client.worldevent;

import com.tacztycoon.client.ClientData;
import com.tacztycoon.config.TycoonConfig;
import com.tacztycoon.network.WorldEventsPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.IGuiOverlay;

/**
 * A compass strip at the top of the screen while a world event is on: the cardinal points slide with your heading and a marker
 * shows which way the tracked (or nearest) event is, with its name, distance and time left underneath.
 */
public class EventMarkerHud implements IGuiOverlay {
    private static final int W = 182;
    private static final float FOV = 90.0F;
    private static float drop;

    @Override
    public void render(ForgeGui gui, GuiGraphics g, float partialTick, int width, int height) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.player == null || mc.level == null || mc.level.dimension() != Level.OVERWORLD
                || !TycoonConfig.CLIENT.eventMarker.get() || mc.screen != null) {
            return;
        }
        WorldEventsPacket.Entry e = WorldEventClient.focus(mc.player);
        if (e == null) {
            return;
        }
        Font font = mc.font;
        int x0 = (width - W) / 2;
        int y = Math.max(4, com.tacztycoon.client.HordeHud.bossBottomNow() + 3);
        long tod = mc.level.getDayTime() % 24000L;
        boolean hordeText = ClientData.finalePhase() != 0
                || (TycoonConfig.CLIENT.hordeCountdown.get() && ClientData.nextHordeDay() == mc.level.getDayTime() / 24000L && tod < 13000L);
        if (hordeText) {
            y += 24;
        }
        // step down below Jade's box while it covers the compass (eased, so it slides rather than jumps)
        int jade = JadeAvoid.bottomIfOver(x0 - 10, x0 + W + 10, y - 1, y + 21);
        float target = jade > 0 ? jade + 3 - y : 0.0F;
        drop += (target - drop) * (target > drop ? 0.35F : 0.15F);
        if (Math.abs(target - drop) < 0.5F) {
            drop = target;
        }
        y += Math.round(drop);
        float yaw = Mth.wrapDegrees(Mth.lerp(partialTick, mc.player.yRotO, mc.player.getYRot()));
        // the strip
        g.fill(x0, y, x0 + W, y + 9, 0x880B1611);
        g.fill(x0, y + 9, x0 + W, y + 10, 0xFF2E7A46);
        String[] names = {"S", "SW", "W", "NW", "N", "NE", "E", "SE"};
        for (int deg = 0; deg < 360; deg += 15) {
            float rel = Mth.wrapDegrees(deg - yaw);
            if (Math.abs(rel) > FOV) {
                continue;
            }
            int px = x0 + W / 2 + Math.round(rel / FOV * (W / 2.0F - 6));
            if (deg % 45 == 0) {
                String n = names[deg / 45];
                int c = n.equals("N") ? 0xFFFF6A5A : 0xFFD6F5DE;
                g.drawString(font, n, px - font.width(n) / 2, y + 1, c, false);
            } else {
                g.fill(px, y + 6, px + 1, y + 9, 0xFF5E7F6A);
            }
        }
        g.fill(x0 + W / 2, y - 1, x0 + W / 2 + 1, y + 1, 0xFFFFFFFF);
        // the marker
        double dx = e.x() + 0.5D - mc.player.getX();
        double dz = e.z() + 0.5D - mc.player.getZ();
        float bearing = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F;
        float rel = Mth.wrapDegrees(bearing - yaw);
        int color = WorldEventClient.color(e);
        long now = mc.level.getGameTime();
        float flash = now - WorldEventClient.arrived() < 200L ? 0.5F + 0.5F * Mth.sin((now + partialTick) * 0.5F) : 1.0F;
        int mcol = mix(color, flash);
        if (Math.abs(rel) <= FOV) {
            int px = x0 + W / 2 + Math.round(rel / FOV * (W / 2.0F - 6));
            diamond(g, px, y + 4, mcol);
        } else {
            String arrow = rel < 0 ? "<" : ">";
            int px = rel < 0 ? x0 - 8 : x0 + W + 3;
            g.drawString(font, arrow, px, y + 1, mcol, true);
        }
        // name, distance, time left
        int dist = (int) Math.round(Math.sqrt(dx * dx + dz * dz));
        int left = WorldEventClient.secondsLeft(e);
        Component line = WorldEventClient.name(e).copy().append("  ").append(Component.literal(dist + " m " + WorldEventClient.compass(dx, dz)))
                .append("  ").append(Component.literal(String.format("%d:%02d", left / 60, left % 60)));
        int lw = font.width(line);
        int ty = y + 13;
        g.pose().pushPose();
        g.pose().translate(width / 2.0F, ty, 0);
        g.pose().scale(0.75F, 0.75F, 1.0F);
        g.drawString(font, line, -lw / 2, 0, color, true);
        g.pose().popPose();
    }

    private static void diamond(GuiGraphics g, int cx, int cy, int color) {
        for (int i = 0; i <= 4; i++) {
            g.fill(cx - i, cy - 4 + i, cx + i + 1, cy - 3 + i, color);
            g.fill(cx - i, cy + 4 - i, cx + i + 1, cy + 5 - i, color);
        }
        g.fill(cx, cy, cx + 1, cy + 1, 0xFF000000);
    }

    private static int mix(int argb, float k) {
        int r = (int) (((argb >> 16) & 0xFF) * k + 255 * (1 - k));
        int gr = (int) (((argb >> 8) & 0xFF) * k + 255 * (1 - k));
        int b = (int) ((argb & 0xFF) * k + 255 * (1 - k));
        return 0xFF000000 | (r << 16) | (gr << 8) | b;
    }
}
