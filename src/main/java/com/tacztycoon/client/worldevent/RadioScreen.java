package com.tacztycoon.client.worldevent;

import com.tacztycoon.economy.Money;
import com.tacztycoon.network.WorldEventsPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;

import java.util.List;

/**
 * The Field Radio: a sweeping radar with the world events around you (up is the way you face), and a list with each one's
 * distance, time left and reward. Click one to make the HUD point to it.
 */
public class RadioScreen extends Screen {
    private static final int BG = 0xF0070F0B;
    private static final int PANEL = 0xF00B1611;
    private static final int LINE = 0xFF244A35;
    private static final int ACCENT = 0xFF5CFF8A;
    private static final int DIM = 0xFF7FA38C;
    private static final int TEXT = 0xFFD6F5DE;
    private static final int RANGE = 160;
    private long opened;

    public RadioScreen() {
        super(Component.translatable("radio.tacztycoon.title"));
    }

    public static void open() {
        Minecraft.getInstance().setScreen(new RadioScreen());
    }

    @Override
    protected void init() {
        opened = System.currentTimeMillis();
        Minecraft.getInstance().getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(
                com.tacztycoon.registry.ModSounds.RADIO.get(), 1.0F, 0.6F));
    }

    private int pw() {
        return Math.min(330, width - 16);
    }

    private int ph() {
        return Math.min(190, height - 16);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        Minecraft mc = Minecraft.getInstance();
        Font font = this.font;
        int pw = pw(), ph = ph();
        int x0 = (width - pw) / 2, y0 = (height - ph) / 2;
        float t = (System.currentTimeMillis() - opened) / 1000.0F;
        float boot = Math.min(1.0F, t / 0.35F);
        g.fill(x0, y0, x0 + pw, y0 + ph, BG);
        g.fill(x0, y0, x0 + pw, y0 + 1, ACCENT);
        g.fill(x0, y0 + ph - 1, x0 + pw, y0 + ph, LINE);
        // header
        String title = getTitle().getString();
        String typed = title.substring(0, Math.min(title.length(), (int) (t * 30)));
        g.drawString(font, typed + ((int) (t * 3) % 2 == 0 ? "_" : ""), x0 + 8, y0 + 6, ACCENT, false);
        Component freq = Component.translatable("radio.tacztycoon.band");
        g.drawString(font, freq, x0 + pw - 8 - font.width(freq), y0 + 6, DIM, false);
        g.fill(x0 + 6, y0 + 17, x0 + pw - 6, y0 + 18, LINE);
        // radar
        int rr = Math.min(56, (ph - 40) / 2);
        int cx = x0 + 10 + rr, cy = y0 + 24 + rr;
        radar(g, cx, cy, rr, t, pt, boot);
        // list
        int lx = cx + rr + 12, ly = y0 + 24, lw = x0 + pw - 8 - lx;
        List<WorldEventsPacket.Entry> events = WorldEventClient.events();
        if (mc.player == null) {
            return;
        }
        if (events.isEmpty()) {
            for (net.minecraft.util.FormattedCharSequence line : font.split(Component.translatable("radio.tacztycoon.quiet"), lw)) {
                g.drawString(font, line, lx, ly, DIM, false);
                ly += 10;
            }
        }
        int i = 0;
        for (WorldEventsPacket.Entry e : events) {
            int ry = ly + i * 34;
            if (ry + 32 > y0 + ph - 14) {
                break;
            }
            boolean tracked = e.id().equals(WorldEventClient.tracked());
            boolean hover = mx >= lx && mx < lx + lw && my >= ry && my < ry + 31;
            float slide = Mth.clamp((t - 0.15F - i * 0.08F) / 0.25F, 0, 1);
            int sx = lx + (int) ((1 - slide) * 30);
            g.fill(sx, ry, sx + lw, ry + 31, hover ? 0xF0142A1E : PANEL);
            g.fill(sx, ry, sx + 2, ry + 31, WorldEventClient.color(e));
            if (tracked) {
                g.fill(sx, ry, sx + lw, ry + 1, ACCENT);
                g.fill(sx, ry + 30, sx + lw, ry + 31, ACCENT);
            }
            g.renderItem(WorldEventClient.icon(e), sx + 5, ry + 3);
            g.drawString(font, WorldEventClient.name(e), sx + 24, ry + 3, WorldEventClient.color(e), false);
            double dx = e.x() + 0.5D - mc.player.getX(), dz = e.z() + 0.5D - mc.player.getZ();
            int dist = (int) Math.round(Math.sqrt(dx * dx + dz * dz));
            int left = WorldEventClient.secondsLeft(e);
            String where = dist + " m " + WorldEventClient.compass(dx, dz) + "   " + String.format("%d:%02d", left / 60, left % 60);
            g.drawString(font, where, sx + 24, ry + 13, TEXT, false);
            String pay = Money.format(e.rewardCents());
            g.drawString(font, pay, sx + lw - 5 - font.width(pay), ry + 3, 0xFFFFC040, false);
            Component hint = Component.translatable(tracked ? "radio.tacztycoon.tracking" : "radio.tacztycoon.track");
            g.pose().pushPose();
            g.pose().translate(sx + 24, ry + 23, 0);
            g.pose().scale(0.75F, 0.75F, 1);
            g.drawString(font, hint, 0, 0, tracked ? ACCENT : DIM, false);
            g.pose().popPose();
            i++;
        }
        Component foot = Component.translatable("radio.tacztycoon.footer");
        g.pose().pushPose();
        g.pose().translate(x0 + 8, y0 + ph - 10, 0);
        g.pose().scale(0.75F, 0.75F, 1);
        g.drawString(font, foot, 0, 0, DIM, false);
        g.pose().popPose();
        super.render(g, mx, my, pt);
    }

    private void radar(GuiGraphics g, int cx, int cy, int r, float t, float pt, float boot) {
        Minecraft mc = Minecraft.getInstance();
        g.fill(cx - r, cy - r, cx + r, cy + r, 0x60040A07);
        for (int ring = 1; ring <= 3; ring++) {
            circle(g, cx, cy, r * ring / 3, ring == 3 ? 0xFF2E7A46 : 0xFF1C3B2A);
        }
        g.fill(cx - r, cy, cx + r, cy + 1, 0xFF1C3B2A);
        g.fill(cx, cy - r, cx + 1, cy + r, 0xFF1C3B2A);
        // sweep
        float sweep = t * 2.2F;
        for (int k = 0; k < 18; k++) {
            float a = sweep - k * 0.035F;
            int alpha = (int) (160 * (1 - k / 18.0F) * boot);
            int col = (alpha << 24) | 0x5CFF8A;
            for (int s = 2; s < r; s += 2) {
                int px = cx + Math.round(Mth.cos(a) * s), py = cy + Math.round(Mth.sin(a) * s);
                g.fill(px, py, px + 1, py + 1, col);
            }
        }
        g.fill(cx - 1, cy - 2, cx + 2, cy + 3, 0xFFFFFFFF); // you
        if (mc.player == null) {
            return;
        }
        float yaw = mc.player.getYRot();
        for (WorldEventsPacket.Entry e : WorldEventClient.events()) {
            double dx = e.x() + 0.5D - mc.player.getX(), dz = e.z() + 0.5D - mc.player.getZ();
            double dist = Math.sqrt(dx * dx + dz * dz);
            float bearing = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F;
            float rel = (float) Math.toRadians(Mth.wrapDegrees(bearing - yaw));
            double rad = Math.min(1.0D, dist / RANGE) * (r - 4);
            int px = cx + (int) Math.round(Math.sin(rel) * rad);
            int py = cy - (int) Math.round(Math.cos(rel) * rad);
            float blink = 0.6F + 0.4F * Mth.sin(t * 6.0F + e.x());
            int c = WorldEventClient.color(e);
            int a = (int) (255 * blink);
            g.fill(px - 2, py - 2, px + 3, py + 3, (a << 24) | (c & 0xFFFFFF));
            if (dist > RANGE) {
                g.fill(px - 3, py - 3, px + 4, py - 2, c);
            }
        }
    }

    private static void circle(GuiGraphics g, int cx, int cy, int r, int color) {
        int steps = Math.max(24, r * 4);
        for (int i = 0; i < steps; i++) {
            double a = i * Math.PI * 2 / steps;
            int px = cx + (int) Math.round(Math.cos(a) * r), py = cy + (int) Math.round(Math.sin(a) * r);
            g.fill(px, py, px + 1, py + 1, color);
        }
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        int pw = pw(), ph = ph();
        int x0 = (width - pw) / 2, y0 = (height - ph) / 2;
        int rr = Math.min(56, (ph - 40) / 2);
        int lx = x0 + 10 + 2 * rr + 12, ly = y0 + 24, lw = x0 + pw - 8 - lx;
        int i = 0;
        for (WorldEventsPacket.Entry e : WorldEventClient.events()) {
            int ry = ly + i * 34;
            if (mx >= lx && mx < lx + lw && my >= ry && my < ry + 31) {
                WorldEventClient.track(e.id().equals(WorldEventClient.tracked()) ? null : e.id());
                Minecraft.getInstance().getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(
                        SoundEvents.UI_BUTTON_CLICK, 1.0F));
                return true;
            }
            i++;
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
