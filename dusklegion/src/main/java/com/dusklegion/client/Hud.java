package com.dusklegion.client;

import com.dusklegion.config.DLConfig;
import com.dusklegion.data.Progression;
import com.dusklegion.echo.EchoEntity;
import com.dusklegion.network.EventPacket;
import com.dusklegion.network.ProfilePacket;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.IGuiOverlay;

/**
 * The HUD: a small level emblem with experience and Umbra bars at the bottom left; round the crosshair, the bind ring on
 * an echo; and a banner across the top for a level gained, the legion unlocked or a shadow's rank.
 */
public final class Hud {
    private Hud() {
    }

    public static final IGuiOverlay STATUS = (ForgeGui gui, GuiGraphics g, float pt, int w, int h) -> {
        Minecraft mc = Minecraft.getInstance();
        ProfilePacket p = ClientState.profile;
        if (p == null || mc.options.hideGui || mc.player == null || mc.player.isSpectator() || !DLConfig.CLIENT.hud.get()) {
            return;
        }
        Font font = mc.font;
        com.dusklegion.config.DLConfig.Corner corner = DLConfig.CLIENT.hudCorner.get();
        boolean right = corner == com.dusklegion.config.DLConfig.Corner.TOP_RIGHT || corner == com.dusklegion.config.DLConfig.Corner.BOTTOM_RIGHT;
        boolean bottom = corner == com.dusklegion.config.DLConfig.Corner.BOTTOM_LEFT || corner == com.dusklegion.config.DLConfig.Corner.BOTTOM_RIGHT;
        int x = right ? w - 108 - DLConfig.CLIENT.hudX.get() : 4 + DLConfig.CLIENT.hudX.get();
        int y = bottom ? h - 33 - DLConfig.CLIENT.hudY.get() : 2 + DLConfig.CLIENT.hudY.get();
        long now = ClientState.now();
        float glow = ClientState.bannerKind == EventPacket.LEVEL ? Math.max(0.0F, 1.0F - (now - ClientState.bannerAt + pt) / 40.0F) : 0.0F;
        RenderSystem.enableBlend();
        g.fill(x + 12, y + 6, x + 104, y + 27, 0x9C0C0A0E);
        g.fill(x + 12, y + 6, x + 104, y + 7, 0x50B08A5A);
        GuiDraw.emblem(g, font, x, y, 30, p.level(), glow);
        float xpFrac = p.need() <= 0 ? 1.0F : (float) p.xp() / p.need();
        GuiDraw.bar(g, x + 33, y + 11, 66, 4, xpFrac, GuiDraw.EMBER_HOT, GuiDraw.EMBER);
        GuiDraw.bar(g, x + 33, y + 20, 66, 3, p.umbra() / Math.max(1.0F, p.maxUmbra()), 0xFFB8A9FF, GuiDraw.DUSK);
        g.pose().pushPose();
        g.pose().translate(x + 33, y + 3.5F, 0.0F);
        g.pose().scale(0.5F, 0.5F, 1.0F);
        String title = Component.translatable("title.dusklegion." + Progression.TITLES[Progression.titleIndex(p.level())]).getString().toUpperCase();
        g.drawString(font, title, 0, 0, 0xFFD9B98A, true);
        String um = Math.round(p.umbra()) + " / " + Math.round(p.maxUmbra());
        if (p.points() > 0) {
            String pts = "+" + p.points();
            g.drawString(font, pts, 132 - font.width(pts), 0, GuiDraw.EMBER_HOT, true);
        }
        g.pose().popPose();
        g.pose().pushPose();
        g.pose().translate(x + 33, y + 25.0F, 0.0F);
        g.pose().scale(0.5F, 0.5F, 1.0F);
        g.drawString(font, um, 0, 0, 0xFFB8A9FF, true);
        if (p.capacity() > 0) {
            String l = p.deployed() + "/" + p.capacity();
            g.drawString(font, l, 132 - font.width(l) - 10, 0, 0xFFD9CFC2, true);
            GuiDraw.diamond(g, 132 - 5, 3.5F, 3.0F, 0xFFE9873A);
        }
        g.pose().popPose();
    };

    public static final IGuiOverlay RING = (ForgeGui gui, GuiGraphics g, float pt, int w, int h) -> {
        Minecraft mc = Minecraft.getInstance();
        ProfilePacket p = ClientState.profile;
        if (p == null || mc.options.hideGui || mc.player == null || mc.screen != null) {
            return;
        }
        Font font = mc.font;
        float cx = w / 2.0F, cy = h / 2.0F;
        long now = ClientState.now();
        float since = now - ClientState.bindResultAt + pt;
        // the result of the last bind, for a moment
        if (since < 40.0F) {
            float a = since < 30.0F ? 1.0F : 1.0F - (since - 30.0F) / 10.0F;
            int alpha = Mth.clamp((int) (a * 255), 8, 255) << 24;
            Component line;
            int color;
            switch (ClientState.bindResult) {
                case 1 -> {
                    line = Component.translatable("hud.dusklegion.bound", ClientState.bindResultText);
                    color = 0xFFC46B;
                    float grow = Math.min(1.0F, since / 6.0F);
                    GuiDraw.arc(g, cx, cy, 14.0F + grow * 10.0F, 16.0F + grow * 10.0F, 0.0F, 360.0F, (int) (a * 200) << 24 | 0xE9873A);
                }
                case 2 -> {
                    line = Component.translatable("hud.dusklegion.broken");
                    color = 0xA89C94;
                }
                case 3 -> {
                    line = Component.translatable("hud.dusklegion.released");
                    color = 0x8C847E;
                }
                default -> {
                    line = Component.translatable("hud.dusklegion.denied." + ClientState.bindResultText,
                            Math.max(1, ClientState.bannerB / 20));
                    color = 0xE07A6A;
                }
            }
            GuiDraw.centered(g, font, line, (int) cx, (int) cy + 22, color | alpha);
        }
        int echoId = ClientState.bindEcho >= 0 ? ClientState.bindEcho : BindClient.looking;
        if (echoId < 0 || !p.canBind() && ClientState.bindEcho < 0) {
            if (echoId >= 0 && !p.canBind()) {
                GuiDraw.centered(g, font, Component.translatable("hud.dusklegion.locked", com.dusklegion.config.DLConfig.COMMON.bindUnlockLevel.get()),
                        (int) cx, (int) cy + 22, 0xC0A89C94);
            }
            return;
        }
        Entity e = mc.level.getEntity(echoId);
        if (!(e instanceof EchoEntity echo)) {
            return;
        }
        float chance = ClientState.bindEcho >= 0 ? ClientState.bindChance : chanceFor(p, echo.power());
        float pulse = 0.5F + 0.5F * Mth.sin((now + pt) * 0.25F);
        // the ring: a dim track, ticks every 30 degrees, and the fill while binding
        GuiDraw.arc(g, cx, cy, 13.0F, 16.0F, 0.0F, 360.0F, 0x70120E14);
        for (int i = 0; i < 12; i++) {
            GuiDraw.arc(g, cx, cy, 16.5F, 18.5F, i * 30.0F - 1.5F, i * 30.0F + 1.5F, 0x90B08A5A);
        }
        if (ClientState.bindEcho >= 0) {
            float frac = Mth.clamp((now - ClientState.bindStart + pt) / ClientState.bindTicks, 0.0F, 1.0F);
            GuiDraw.arc(g, cx, cy, 13.0F, 16.0F, 0.0F, frac * 360.0F, 0xFFE9873A);
            GuiDraw.arc(g, cx, cy, 12.0F, 17.0F, frac * 360.0F - 4.0F, frac * 360.0F, 0xFFFFE0A0);
        } else {
            GuiDraw.arc(g, cx, cy, 13.0F, 16.0F, 0.0F, 360.0F, (int) (60 + 60 * pulse) << 24 | 0xE9873A);
        }
        Component name = Component.literal(echo.displayName()).withStyle(ChatFormatting.BOLD);
        GuiDraw.centered(g, font, name, (int) cx, (int) cy - 32, 0xFFEDE3D6);
        Component sub;
        int subColor;
        if (chance <= 0.0F) {
            sub = Component.translatable("hud.dusklegion.too_strong");
            subColor = 0xFFE07A6A;
        } else if (ClientState.bindEcho >= 0) {
            sub = Component.translatable("hud.dusklegion.binding", Math.round(chance * 100.0F));
            subColor = 0xFFFFC46B;
        } else {
            sub = Component.translatable("hud.dusklegion.hold", BindClient.BIND.getTranslatedKeyMessage(), Math.round(chance * 100.0F),
                    Math.round(Progression.bindCost(echo.power())));
            subColor = p.umbra() >= Progression.bindCost(echo.power()) ? 0xFFD9CFC2 : 0xFFE07A6A;
        }
        GuiDraw.centered(g, font, sub, (int) cx, (int) cy + 22, subColor);
    };

    /** The client's own estimate of the bind chance (the server rolls the real one with the same formula). */
    static float chanceFor(ProfilePacket p, float power) {
        float ratio = power / Math.max(1.0F, p.bindPower());
        if (ratio > 1.25F) {
            return 0.0F;
        }
        float c = ratio <= 0.5F ? 0.95F : Mth.lerp((ratio - 0.5F) / 0.75F, 0.95F, 0.15F);
        c += p.stats()[3] * 0.003F;
        return Mth.clamp(c, 0.0F, 0.98F);
    }

    public static final IGuiOverlay BANNER = (ForgeGui gui, GuiGraphics g, float pt, int w, int h) -> {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || ClientState.bannerKind < 0) {
            return;
        }
        float t = ClientState.now() - ClientState.bannerAt + pt;
        float life = 90.0F;
        if (t < 0.0F || t > life) {
            return;
        }
        float a = t < 8.0F ? t / 8.0F : t > life - 20.0F ? (life - t) / 20.0F : 1.0F;
        int alpha = Mth.clamp((int) (a * 255.0F), 8, 255) << 24;
        Font font = mc.font;
        int cx = w / 2;
        int y = (int) (h * 0.2F);
        Component big;
        Component small;
        switch (ClientState.bannerKind) {
            case EventPacket.LEVEL -> {
                big = Component.translatable("banner.dusklegion.level", ClientState.bannerA);
                small = Component.translatable("banner.dusklegion.points", ClientState.bannerB, BindClient.LEGION.getTranslatedKeyMessage());
            }
            case EventPacket.UNLOCK -> {
                big = Component.translatable("banner.dusklegion.unlock");
                small = Component.translatable("banner.dusklegion.unlock_sub", BindClient.BIND.getTranslatedKeyMessage());
            }
            default -> {
                big = Component.translatable("banner.dusklegion.rank", ClientState.bannerText,
                        Component.translatable("rank.dusklegion." + Progression.RANKS[Mth.clamp(ClientState.bannerA, 0, 4)]));
                small = Component.translatable("banner.dusklegion.rank_sub");
            }
        }
        // a dark band with ember rules, the title scaled up
        int bw = Math.max(font.width(big) * 2, font.width(small)) + 60;
        RenderSystem.enableBlend();
        // fades out toward both ends (drawn in thin strips: GUI gradients only run top to bottom)
        int half = bw / 2;
        for (int dx = 0; dx < half; dx += 2) {
            // 0 at the outer ends, full from a third of the way in
            float k = Mth.clamp((float) dx / half * 1.6F, 0.0F, 1.0F);
            int col = (int) (a * 180 * k * k) << 24 | 0x0B0809;
            g.fill(cx - half + dx, y - 6, cx - half + dx + 2, y + 34, col);
            g.fill(cx + half - dx - 2, y - 6, cx + half - dx, y + 34, col);
        }
        g.fill(cx - bw / 2 + 20, y - 6, cx + bw / 2 - 20, y - 5, (int) (a * 200) << 24 | 0xB08A5A);
        g.fill(cx - bw / 2 + 20, y + 33, cx + bw / 2 - 20, y + 34, (int) (a * 200) << 24 | 0xB08A5A);
        GuiDraw.diamond(g, cx - bw / 2 + 18, y - 5.5F, 2.5F, (int) (a * 255) << 24 | 0xE9873A);
        GuiDraw.diamond(g, cx + bw / 2 - 18, y - 5.5F, 2.5F, (int) (a * 255) << 24 | 0xE9873A);
        float swell = 1.0F + Math.max(0.0F, 1.0F - t / 10.0F) * 0.25F;
        g.pose().pushPose();
        g.pose().translate(cx, y + 2, 0.0F);
        g.pose().scale(2.0F * swell, 2.0F * swell, 1.0F);
        g.drawString(font, big, -font.width(big) / 2, 0, 0xFFC46B | alpha, true);
        g.pose().popPose();
        GuiDraw.centered(g, font, small, cx, y + 22, 0xD9CFC2 | alpha);
    };
}
