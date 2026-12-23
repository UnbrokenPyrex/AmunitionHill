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
        // the hunter rank, in its colour, after the title
        int hr = com.dusklegion.data.HunterRank.of(p.level());
        String rank = com.dusklegion.data.HunterRank.LETTERS[hr] + "-RANK";
        g.drawString(font, rank, font.width(title) + 6, 0, 0xFF000000 | com.dusklegion.data.HunterRank.COLORS[hr], true);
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
            String l = p.field() + "/" + p.capacity();
            g.drawString(font, l, 132 - font.width(l) - 10, 0, 0xFFD9CFC2, true);
            GuiDraw.diamond(g, 132 - 5, 3.5F, 3.0F, 0xFFE9873A);
            // the legion's stance, between the Umbra and the field count
            com.dusklegion.shadow.Stance st = com.dusklegion.shadow.Stance.byIndex(p.stance());
            String sn = Component.translatable("stance.dusklegion." + st.id + ".short").getString().toUpperCase();
            int sx = font.width(um) + 8;
            g.drawString(font, sn, sx, 0, st.color, true);
        }
        g.pose().popPose();
        roster(g, font, x + 33, y + 29);
        whisper(g, font, x, bottom ? y - 36 : y + 62, pt);
        gateLine(g, font, x, bottom ? y - 47 : y + 73);
        // the ability bar sits just above the emblem (below it in a top corner), clear of the hotbar
        abilityBar(g, font, p, right ? x + 16 : x + 2, bottom ? y - 25 : y + 36, pt);
    };

    /** The legion in the field by calling: a letter in each calling's colour and how many (B2 R3 D1 M1). */
    private static void roster(GuiGraphics g, Font font, int x, int y) {
        int[] n = new int[com.dusklegion.shadow.Calling.values().length];
        int total = 0;
        for (com.dusklegion.network.LegionPacket.Entry e : ClientState.legion) {
            if (e.deployed() && e.calling() >= 0 && e.calling() < n.length) {
                n[e.calling()]++;
                total++;
            }
        }
        if (total == 0) {
            return;
        }
        g.pose().pushPose();
        g.pose().translate(x, y, 0.0F);
        g.pose().scale(0.5F, 0.5F, 1.0F);
        int cx = 0;
        for (com.dusklegion.shadow.Calling c : com.dusklegion.shadow.Calling.values()) {
            if (n[c.ordinal()] == 0) {
                continue;
            }
            String s = c.letter + "" + n[c.ordinal()];
            g.drawString(font, s, cx, 0, c.color, true);
            cx += font.width(s) + 5;
        }
        g.pose().popPose();
    }

    /** The gate you are in (its halls and time), else the nearest open gate: its kind, distance, way and time left. */
    private static void gateLine(GuiGraphics g, Font font, int x, int y) {
        Minecraft mc = Minecraft.getInstance();
        if (ClientState.gates.isEmpty() || mc.player == null) {
            return;
        }
        long elapsed = (ClientState.now() - ClientState.gatesAt) / 20L;
        com.dusklegion.network.GatesPacket.Entry show = null;
        double best = Double.MAX_VALUE;
        for (com.dusklegion.network.GatesPacket.Entry e : ClientState.gates) {
            if (e.here()) {
                show = e;
                break;
            }
            double d = mc.player.position().distanceToSqr(e.x() + 0.5D, e.y(), e.z() + 0.5D);
            if (d < best && d < 700.0D * 700.0D) {
                best = d;
                show = e;
            }
        }
        if (show == null) {
            return;
        }
        com.dusklegion.gate.GateTier gt = com.dusklegion.gate.GateTier.byIndex(show.tier() & 15);
        long left = Math.max(0L, show.secondsLeft() - elapsed);
        String time = String.format(java.util.Locale.ROOT, "%d:%02d", left / 60L, left % 60L);
        Component name = Component.translatable("gate.dusklegion." + gt.id).copy().append(" [" + com.dusklegion.data.HunterRank.LETTERS[gt.ordinal()] + "]");
        Component text;
        if (show.here()) {
            text = show.cleared() ? Component.translatable("hud.dusklegion.gate_cleared", name, time)
                    : Component.translatable("hud.dusklegion.gate_inside", name, show.hallsDone(), show.halls(), time);
        } else {
            double dx = show.x() + 0.5D - mc.player.getX(), dz = show.z() + 0.5D - mc.player.getZ();
            String[] dirs = {"north", "north_east", "east", "south_east", "south", "south_west", "west", "north_west"};
            int i = (int) Math.floorMod(Math.round(Math.toDegrees(Math.atan2(dx, -dz)) / 45.0D), 8);
            text = Component.translatable("hud.dusklegion.gate", name, Math.round(Math.sqrt(best)), Component.translatable("dir.dusklegion." + dirs[i]), time);
        }
        if (show.tier() >> 4 != 0) {
            Component om = Component.empty();
            for (com.dusklegion.gate.Omen o : com.dusklegion.gate.Omen.of(show.tier() >> 4)) {
                ((net.minecraft.network.chat.MutableComponent) om).append(Component.literal(" \u25C6").withStyle(st -> st.withColor(o.color)));
            }
            text = text.copy().append(om);
        }
        int w = (int) (font.width(text) * 0.75F);
        g.fill(x, y - 2, x + w + 14, y + 8, 0x900C0A0E);
        GuiDraw.diamond(g, x + 5, y + 3, 2.5F, 0xFF000000 | gt.color);
        g.pose().pushPose();
        g.pose().translate(x + 10, y, 0);
        g.pose().scale(0.75F, 0.75F, 1.0F);
        g.drawString(font, text, 0, 0, 0xFF000000 | gt.color, true);
        g.pose().popPose();
    }

    /** What a shadow just said, fading after a few seconds. */
    private static void whisper(GuiGraphics g, Font font, int x, int y, float pt) {
        long age = ClientState.now() - ClientState.whisperAt;
        if (ClientState.whisper == null || age > 100 || !DLConfig.CLIENT.whispers.get()) {
            return;
        }
        float a = age < 5 ? (age + pt) / 5.0F : age > 80 ? Math.max(0.0F, 1.0F - (age - 80 + pt) / 20.0F) : 1.0F;
        int alpha = Mth.clamp((int) (a * 255), 8, 255) << 24;
        int w = font.width(ClientState.whisper);
        g.fill(x, y - 2, x + (int) (w * 0.75F) + 6, y + 8, (int) (a * 150) << 24 | 0x0C0A0E);
        g.pose().pushPose();
        g.pose().translate(x + 3, y, 0);
        g.pose().scale(0.75F, 0.75F, 1.0F);
        g.drawString(font, ClientState.whisper, 0, 0, alpha | 0xC8BEDC, true);
        g.pose().popPose();
    }

    /** The ability bar: four slots with the art's icon, its cooldown and its key; hold the bind key and press 1-4. */
    private static void abilityBar(GuiGraphics g, Font font, ProfilePacket p, int x, int y, float pt) {
        if (p.slots() == null || p.level() < com.dusklegion.ability.Ability.values()[0].level) {
            return;
        }
        long now = ClientState.now();
        boolean armed = BindClient.armed();
        g.fill(x - 2, y - 1, x + 88, y + 23, 0x9C0C0A0E);
        g.fill(x - 2, y - 1, x + 88, y, 0x50B08A5A);
        for (int i = 0; i < com.dusklegion.ability.Ability.SLOTS; i++) {
            int sx = x + i * 22;
            int sy = y + 1;
            com.dusklegion.ability.Ability a = com.dusklegion.ability.Ability.byIndex(ClientState.slotAbility(i));
            boolean denied = ClientState.deniedSlot == i && now - ClientState.deniedAt < 12;
            if (denied) {
                sx += (int) (Mth.sin((now - ClientState.deniedAt + pt) * 2.2F) * 2.0F);
            }
            // the frame: dark well, bronze bevel (ember while the bind key is held)
            g.fill(sx, sy, sx + 20, sy + 20, 0xFF0A080B);
            g.fill(sx + 1, sy + 1, sx + 19, sy + 2, armed ? GuiDraw.EMBER : 0xFF8A6C47);
            g.fill(sx + 1, sy + 1, sx + 2, sy + 19, armed ? GuiDraw.EMBER : 0xFF7A5E3E);
            g.fill(sx + 1, sy + 18, sx + 19, sy + 19, 0xFF3A2C20);
            g.fill(sx + 18, sy + 1, sx + 19, sy + 19, 0xFF3A2C20);
            g.fill(sx + 2, sy + 2, sx + 18, sy + 18, 0xFF15121A);
            if (a != null) {
                GuiDraw.icon(g, com.dusklegion.ability.Ability.ICON_BASE + a.ordinal(), sx + 2, sy + 2, 16);
                int left = ClientState.coolingLeft(i);
                int total = p.cooldowns() != null && a.ordinal() < p.cooldowns().length ? Math.max(1, p.cooldowns()[a.ordinal()]) : 1;
                if (left > 0) {
                    int hgt = Mth.clamp(Math.round(16.0F * left / total), 1, 16);
                    g.fill(sx + 2, sy + 2, sx + 18, sy + 2 + hgt, 0xB8000000);
                    String secs = String.valueOf((left + 19) / 20);
                    g.pose().pushPose();
                    g.pose().translate(sx + 10 - font.width(secs) * 0.375F, sy + 7, 0);
                    g.pose().scale(0.75F, 0.75F, 1.0F);
                    g.drawString(font, secs, 0, 0, 0xFFEDE3D6, true);
                    g.pose().popPose();
                } else if (p.umbra() < a.cost) {
                    g.fill(sx + 2, sy + 2, sx + 18, sy + 18, 0x70300A12);
                }
                float flash = 1.0F - (now - ClientState.castAt[i] + pt) / 10.0F;
                if (flash > 0.0F) {
                    g.fill(sx + 2, sy + 2, sx + 18, sy + 18, (int) (flash * 150) << 24 | 0xFFE0B0);
                }
            }
            if (denied) {
                g.fill(sx, sy, sx + 20, sy + 1, 0xFFE0503C);
                g.fill(sx, sy + 19, sx + 20, sy + 20, 0xFFE0503C);
                g.fill(sx, sy, sx + 1, sy + 20, 0xFFE0503C);
                g.fill(sx + 19, sy, sx + 20, sy + 20, 0xFFE0503C);
            }
            // the key, in the corner
            g.pose().pushPose();
            g.pose().translate(sx + 15, sy + 13.5F, 0);
            g.pose().scale(0.5F, 0.5F, 1.0F);
            g.drawString(font, String.valueOf(i + 1), 0, 0, armed ? GuiDraw.EMBER_HOT : 0xFFB0A090, true);
            g.pose().popPose();
        }
        // why the last try did not work, just above the bar
        if (now - ClientState.deniedAt < 40 && !ClientState.deniedWhy.isEmpty()) {
            Component why = Component.translatable("cast.dusklegion." + ClientState.deniedWhy, ClientState.deniedN,
                    BindClient.LEGION.getTranslatedKeyMessage());
            g.pose().pushPose();
            g.pose().translate(x, y - 8, 0);
            g.pose().scale(0.75F, 0.75F, 1.0F);
            g.drawString(font, why, 0, 0, 0xFFE8A090, true);
            g.pose().popPose();
        } else if (armed) {
            g.pose().pushPose();
            g.pose().translate(x, y - 8, 0);
            g.pose().scale(0.75F, 0.75F, 1.0F);
            g.drawString(font, Component.translatable("hud.dusklegion.armed"), 0, 0, GuiDraw.EMBER_HOT, true);
            g.pose().popPose();
        }
    }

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
            case EventPacket.ABILITY -> {
                com.dusklegion.ability.Ability ab = com.dusklegion.ability.Ability.byIndex(ClientState.bannerA);
                big = Component.translatable("banner.dusklegion.ability",
                        Component.translatable("ability.dusklegion." + (ab == null ? "unknown" : ab.id)));
                small = Component.translatable("banner.dusklegion.ability_sub", BindClient.BIND.getTranslatedKeyMessage(),
                        BindClient.LEGION.getTranslatedKeyMessage());
            }
            case EventPacket.GATE_OPEN -> {
                com.dusklegion.gate.GateTier gt = com.dusklegion.gate.GateTier.byIndex(ClientState.bannerA & 15);
                big = Component.translatable("banner.dusklegion.gate_open", com.dusklegion.data.HunterRank.LETTERS[gt.ordinal()] + "-RANK "
                        + Component.translatable("gate.dusklegion." + gt.id).getString().toUpperCase());
                small = Component.translatable("banner.dusklegion.gate_open_sub", ClientState.bannerB, Component.translatable(ClientState.bannerText),
                        gt.level, Math.round(ClientState.bannerF));
            }
            case EventPacket.GATE_ENTER -> {
                com.dusklegion.gate.GateTier gt = com.dusklegion.gate.GateTier.byIndex(ClientState.bannerA & 15);
                big = Component.translatable("banner.dusklegion.gate_enter", Component.translatable("gate.dusklegion." + gt.id).getString().toUpperCase());
                small = Component.translatable("banner.dusklegion.gate_enter_sub", ClientState.bannerText, ClientState.bannerB);
            }
            case EventPacket.GATE_CLEAR -> {
                big = Component.translatable("banner.dusklegion.gate_clear");
                small = Component.translatable("banner.dusklegion.gate_clear_sub", ClientState.bannerText, ClientState.bannerB,
                        Math.round(ClientState.bannerF));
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
        int bigColor = ClientState.bannerKind == EventPacket.GATE_OPEN || ClientState.bannerKind == EventPacket.GATE_ENTER
                ? com.dusklegion.gate.GateTier.byIndex(ClientState.bannerA & 15).color : 0xFFC46B;
        g.drawString(font, big, -font.width(big) / 2, 0, bigColor | alpha, true);
        g.pose().popPose();
        GuiDraw.centered(g, font, small, cx, y + 22, 0xD9CFC2 | alpha);
        if ((ClientState.bannerKind == EventPacket.GATE_OPEN || ClientState.bannerKind == EventPacket.GATE_ENTER) && ClientState.bannerA >> 4 != 0) {
            Component omens = com.dusklegion.gate.Omen.line(ClientState.bannerA >> 4);
            int ow = font.width(omens);
            g.fill(cx - ow / 2 - 6, y + 37, cx + ow / 2 + 6, y + 49, (int) (a * 170) << 24 | 0x0B0809);
            GuiDraw.centered(g, font, omens, cx, y + 39, 0xFFFFFF | alpha);
        }
        if (ClientState.bannerKind == EventPacket.ABILITY) {
            // the new art's icon above the band
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, a);
            GuiDraw.icon(g, com.dusklegion.ability.Ability.ICON_BASE + ClientState.bannerA, cx - 12, y - 32, 24);
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        }
    };
}
