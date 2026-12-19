package com.dusklegion.client;

import com.dusklegion.ability.Ability;
import com.dusklegion.data.Progression;
import com.dusklegion.data.Stat;
import com.dusklegion.network.ActionPacket;
import com.dusklegion.network.DLNetwork;
import com.dusklegion.network.LegionPacket;
import com.dusklegion.network.ProfilePacket;
import com.dusklegion.registry.DLSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The Dusk Legion screen: Ascension (level, experience, Umbra and the five stats to spend points on), Legion (every
 * shadow as a card with its likeness, rank and state, to summon, dismiss or release) and a short Guide.
 */
public class LegionScreen extends Screen {
    private static final int W = 320, H = 210;
    private static final String[] TABS = {"ascension", "legion", "abilities", "guide"};
    private static int tab;
    private int left, top;
    private int page;
    private UUID selected;
    private long releaseArmed = -1000L;
    private final Map<UUID, Entity> previews = new HashMap<>();
    private long previewVersion = -1;

    public LegionScreen() {
        super(Component.translatable("screen.dusklegion.title"));
    }

    @Override
    protected void init() {
        left = (width - W) / 2;
        top = (height - H) / 2;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void removed() {
        for (Entity e : previews.values()) {
            ShadowLook.GHOSTS.remove(e);
        }
        previews.clear();
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        GuiDraw.panel(g, left, top, W, H);
        Font font = this.font;
        // header: the mod's name between bronze rules, and the tabs
        g.pose().pushPose();
        g.pose().translate(left + 14, top + 11, 0);
        g.drawString(font, Component.translatable("screen.dusklegion.title").withStyle(ChatFormatting.BOLD), 0, 0, GuiDraw.EMBER_HOT, true);
        g.pose().popPose();
        int tx = left + W - 14;
        for (int i = TABS.length - 1; i >= 0; i--) {
            Component label = Component.translatable("screen.dusklegion.tab." + TABS[i]);
            int tw = font.width(label) + 12;
            tx -= tw;
            boolean hover = mx >= tx && mx < tx + tw && my >= top + 7 && my < top + 21;
            if (i == tab) {
                g.fill(tx, top + 7, tx + tw, top + 21, 0xA0201A22);
                g.fill(tx, top + 20, tx + tw, top + 21, GuiDraw.EMBER);
            } else if (hover) {
                g.fill(tx, top + 7, tx + tw, top + 21, 0x60201A22);
            }
            g.drawString(font, label, tx + 6, top + 10, i == tab ? GuiDraw.TEXT : GuiDraw.TEXT_DIM, true);
            tx -= 3;
        }
        g.fill(left + 12, top + 24, left + W - 12, top + 25, 0x60B08A5A);
        ProfilePacket p = ClientState.profile;
        if (p == null) {
            GuiDraw.centered(g, font, Component.translatable("screen.dusklegion.waiting"), left + W / 2, top + H / 2, GuiDraw.TEXT_DIM);
            return;
        }
        switch (tab) {
            case 0 -> ascension(g, p, mx, my);
            case 1 -> legion(g, p, mx, my, pt);
            case 2 -> abilities(g, p, mx, my);
            default -> guide(g);
        }
        super.render(g, mx, my, pt);
    }

    // ------------------------------------------------------------------------------------------ ascension

    private void ascension(GuiGraphics g, ProfilePacket p, int mx, int my) {
        Font font = this.font;
        int x = left + 16, y = top + 34;
        GuiDraw.well(g, x, y, 112, 160);
        long now = ClientState.now();
        float glow = 0.35F + 0.25F * Mth.sin(now * 0.08F);
        GuiDraw.emblem(g, font, x + 26, y + 8, 60, p.level(), glow);
        String title = Component.translatable("title.dusklegion." + Progression.TITLES[Progression.titleIndex(p.level())]).getString();
        GuiDraw.centered(g, font, Component.literal(title).withStyle(ChatFormatting.BOLD), x + 56, y + 72, 0xFFD9B98A);
        // experience
        g.drawString(font, Component.translatable("screen.dusklegion.experience"), x + 8, y + 88, GuiDraw.TEXT_DIM, false);
        GuiDraw.bar(g, x + 8, y + 99, 96, 5, p.need() <= 0 ? 1.0F : (float) p.xp() / p.need(), GuiDraw.EMBER_HOT, GuiDraw.EMBER);
        small(g, p.xp() + " / " + p.need(), x + 104, y + 107, GuiDraw.TEXT_DIM, true);
        // umbra
        g.drawString(font, Component.translatable("screen.dusklegion.umbra"), x + 8, y + 116, GuiDraw.TEXT_DIM, false);
        GuiDraw.bar(g, x + 8, y + 127, 96, 5, p.umbra() / Math.max(1.0F, p.maxUmbra()), 0xFFB8A9FF, GuiDraw.DUSK);
        small(g, Math.round(p.umbra()) + " / " + Math.round(p.maxUmbra()) + "   +" + String.format(java.util.Locale.ROOT, "%.1f", p.regen()) + "/s",
                x + 104, y + 135, 0xFFB8A9FF, true);
        // the legion in numbers
        small(g, Component.translatable("screen.dusklegion.legion_line", p.deployed(), p.capacity(), p.legionSize()).getString(), x + 8, y + 146,
                GuiDraw.TEXT, false);
        small(g, Component.translatable("screen.dusklegion.power_line", Math.round(p.bindPower())).getString(), x + 8, y + 153, GuiDraw.TEXT_DIM, false);

        // the stats
        int sx = left + 136, sy = top + 34;
        GuiDraw.well(g, sx, sy, 168, 160);
        Component pts = Component.translatable("screen.dusklegion.points", p.points());
        g.drawString(font, pts, sx + 8, sy + 7, p.points() > 0 ? GuiDraw.EMBER_HOT : GuiDraw.TEXT_DIM, true);
        Stat[] stats = Stat.values();
        for (int i = 0; i < stats.length; i++) {
            Stat s = stats[i];
            int ry = sy + 22 + i * 27;
            boolean hover = mx >= sx + 4 && mx < sx + 164 && my >= ry - 2 && my < ry + 24;
            if (hover) {
                g.fill(sx + 4, ry - 2, sx + 164, ry + 24, 0x30E9873A);
            }
            GuiDraw.icon(g, i, sx + 8, ry + 1, 20);
            g.drawString(font, Component.translatable("stat.dusklegion." + s.id), sx + 33, ry + 2, 0xFF000000 | s.color, true);
            String val = String.valueOf(p.stats()[i]);
            g.drawString(font, val, sx + 128 - font.width(val), ry + 2, GuiDraw.TEXT, true);
            small(g, Component.translatable("stat.dusklegion." + s.id + ".effect", effect(s, p.stats()[i])).getString(), sx + 33, ry + 14,
                    GuiDraw.TEXT_DIM, false);
            // the + button
            int bx = sx + 140, by = ry + 1;
            boolean can = p.points() > 0;
            boolean bh = can && mx >= bx && mx < bx + 16 && my >= by && my < by + 16;
            g.fill(bx, by, bx + 16, by + 16, can ? (bh ? 0xFF6B4A2A : 0xFF3A2A1E) : 0xFF1E1A20);
            g.fill(bx, by, bx + 16, by + 1, can ? 0xFFE9873A : 0xFF3A3236);
            g.fill(bx, by + 15, bx + 16, by + 16, 0xFF0A080B);
            g.drawString(font, "+", bx + 5, by + 4, can ? GuiDraw.EMBER_HOT : 0xFF5A5258, false);
        }
    }

    private static String effect(Stat s, int v) {
        return switch (s) {
            case MIGHT -> "+" + String.format(java.util.Locale.ROOT, "%.1f", v * 1.5F) + "%";
            case VIGOR -> "+" + v;
            case SWIFTNESS -> "+" + String.format(java.util.Locale.ROOT, "%.1f", v * 0.5F) + "%";
            case FOCUS -> "+" + v * 5;
            case DOMINION -> "+" + String.format(java.util.Locale.ROOT, "%.1f", v * 1.5F) + "%";
        };
    }

    // ------------------------------------------------------------------------------------------ legion

    private void legion(GuiGraphics g, ProfilePacket p, int mx, int my, float pt) {
        Font font = this.font;
        List<LegionPacket.Entry> all = ClientState.legion;
        if (previewVersion != ClientState.legionVersion) {
            previewVersion = ClientState.legionVersion;
        }
        int gx = left + 16, gy = top + 32;
        if (all.isEmpty()) {
            GuiDraw.well(g, gx, gy, W - 32, 140);
            List<FormattedCharSequence> lines = font.split(Component.translatable(p.canBind() ? "screen.dusklegion.empty"
                    : "screen.dusklegion.empty_locked", com.dusklegion.config.DLConfig.COMMON.bindUnlockLevel.get()), W - 80);
            int ly = gy + 60 - lines.size() * 5;
            for (FormattedCharSequence l : lines) {
                g.drawString(font, l, left + W / 2 - font.width(l) / 2, ly, GuiDraw.TEXT_DIM, false);
                ly += 11;
            }
        }
        int perPage = 10;
        int pages = Math.max(1, (all.size() + perPage - 1) / perPage);
        page = Mth.clamp(page, 0, pages - 1);
        long now = ClientState.now();
        for (int i = 0; i < perPage; i++) {
            int idx = page * perPage + i;
            if (idx >= all.size()) {
                break;
            }
            LegionPacket.Entry e = all.get(idx);
            int cx = gx + (i % 5) * 58, cy = gy + (i / 5) * 67;
            boolean sel = e.id().equals(selected);
            boolean hover = mx >= cx && mx < cx + 54 && my >= cy && my < cy + 64;
            g.fill(cx, cy, cx + 54, cy + 64, sel ? 0xE0241B1A : hover ? 0xD01C1719 : 0xC0120F13);
            int edge = sel ? GuiDraw.EMBER : e.deployed() ? 0xFF8A6A40 : 0xFF3A3034;
            g.fill(cx, cy, cx + 54, cy + 1, edge);
            g.fill(cx, cy + 63, cx + 54, cy + 64, edge);
            g.fill(cx, cy, cx + 1, cy + 64, edge);
            g.fill(cx + 53, cy, cx + 54, cy + 64, edge);
            // likeness
            Entity like = preview(e);
            if (like instanceof LivingEntity le) {
                float size = Math.max(le.getBbHeight(), le.getBbWidth() * 1.2F);
                int scale = (int) Mth.clamp(36.0F / Math.max(0.3F, size), 6.0F, 40.0F);
                g.enableScissor(cx + 1, cy + 1, cx + 53, cy + 49);
                InventoryScreen.renderEntityInInventoryFollowsMouse(g, cx + 27, cy + 45, scale, cx + 27 - mx, cy + 22 - my, le);
                g.disableScissor();
            }
            // rank pips
            for (int r = 0; r < 5; r++) {
                GuiDraw.diamond(g, cx + 7 + r * 5, cy + 6, 1.8F, r <= e.rank() ? 0xFFE9873A : 0xFF3A3034);
            }
            // name, health or state
            cardName(g, e.name(), cx + 27, cy + 50);
            if (e.restTicks() > 0) {
                small(g, Component.translatable("screen.dusklegion.reforming", (e.restTicks() + 19) / 20).getString(), cx + 4, cy + 57, 0xFF9C9087, false);
            } else {
                GuiDraw.bar(g, cx + 4, cy + 59, 46, 2, e.health() / Math.max(1.0F, e.maxHealth()) / Math.max(1.0F, 1.0F),
                        e.deployed() ? 0xFFE07A6A : 0xFF8A5A5A, e.deployed() ? 0xFFB8403A : 0xFF5A3A3A);
            }
            if (e.deployed()) {
                GuiDraw.diamond(g, cx + 48, cy + 6, 2.5F, 0xFFFFC46B);
            }
        }
        if (pages > 1) {
            String pg = (page + 1) + " / " + pages;
            g.drawString(font, pg, left + W / 2 - font.width(pg) / 2, top + 167, GuiDraw.TEXT_DIM, false);
            button(g, left + W / 2 - 40, top + 164, 14, "<", page > 0, mx, my);
            button(g, left + W / 2 + 26, top + 164, 14, ">", page < pages - 1, mx, my);
        }
        // the selected shadow's details and orders
        LegionPacket.Entry sel = find(selected);
        int by = top + H - 24;
        g.fill(left + 12, by - 6, left + W - 12, by - 5, 0x60B08A5A);
        if (sel != null) {
            int next = sel.rank() < 4 ? Progression.RANK_KILLS[sel.rank() + 1] : -1;
            String rank = Component.translatable("rank.dusklegion." + Progression.RANKS[sel.rank()]).getString();
            String info = rank + " · " + Component.translatable("screen.dusklegion.kills", sel.kills()).getString()
                    + (next > 0 ? " (" + next + ")" : "") + " · " + Math.round(sel.health()) + "/" + Math.round(sel.maxHealth()) + " ♥";
            g.drawString(font, sel.name(), left + 16, by, GuiDraw.TEXT, true);
            small(g, info, left + 16, by + 10, GuiDraw.TEXT_DIM, false);
            int bx = left + W - 16;
            boolean armed = now - releaseArmed < 60;
            bx = textButton(g, bx, by, Component.translatable(armed ? "screen.dusklegion.confirm" : "screen.dusklegion.release"), true, mx, my,
                    armed ? 0xFFE07A6A : GuiDraw.TEXT_DIM);
            textButton(g, bx - 4, by, Component.translatable(sel.deployed() ? "screen.dusklegion.dismiss" : "screen.dusklegion.summon"),
                    sel.deployed() || sel.restTicks() == 0, mx, my, GuiDraw.EMBER_HOT);
        } else {
            int bx = left + W - 16;
            bx = textButton(g, bx, by, Component.translatable("screen.dusklegion.dismiss_all"), p.deployed() > 0, mx, my, GuiDraw.TEXT_DIM);
            textButton(g, bx - 4, by, Component.translatable("screen.dusklegion.summon_all"), p.legionSize() > p.deployed(), mx, my, GuiDraw.EMBER_HOT);
            small(g, Component.translatable("screen.dusklegion.legion_line", p.deployed(), p.capacity(), p.legionSize()).getString(), left + 16, by + 4,
                    GuiDraw.TEXT_DIM, false);
        }
    }

    private LegionPacket.Entry find(UUID id) {
        if (id == null) {
            return null;
        }
        for (LegionPacket.Entry e : ClientState.legion) {
            if (e.id().equals(id)) {
                return e;
            }
        }
        return null;
    }

    private Entity preview(LegionPacket.Entry e) {
        Entity like = previews.get(e.id());
        if (like == null && minecraft != null && minecraft.level != null) {
            EntityType<?> type = EntityType.byString(e.type()).orElse(null);
            if (type != null) {
                like = type.create(minecraft.level);
                if (like != null) {
                    try {
                        like.load(e.look());
                    } catch (RuntimeException ignored) {
                    }
                    ShadowLook.GHOSTS.add(like);
                    previews.put(e.id(), like);
                }
            }
        }
        return like;
    }

    // ------------------------------------------------------------------------------------------ abilities

    private static int chosen;

    private void abilities(GuiGraphics g, ProfilePacket p, int mx, int my) {
        Font font = this.font;
        Ability[] all = Ability.values();
        int lx = left + 14, ly = top + 32;
        GuiDraw.well(g, lx, ly, 180, 166);
        for (int i = 0; i < all.length; i++) {
            Ability a = all[i];
            int ry = ly + 4 + i * 27;
            boolean open = a.unlocked(p.level());
            boolean sel = i == chosen;
            if (sel) {
                g.fill(lx + 3, ry, lx + 177, ry + 25, 0x48E9873A);
                g.fill(lx + 3, ry, lx + 4, ry + 25, GuiDraw.EMBER);
            } else if (hit(mx, my, lx + 3, ry, 174, 25)) {
                g.fill(lx + 3, ry, lx + 177, ry + 25, 0x24E9873A);
            }
            GuiDraw.slot(g, lx + 6, ry + 2, 21, false);
            GuiDraw.icon(g, Ability.ICON_BASE + i, lx + 8, ry + 4, 17);
            if (!open) {
                g.fill(lx + 8, ry + 4, lx + 25, ry + 21, 0xB0000000);
            }
            g.drawString(font, Component.translatable("ability.dusklegion." + a.id), lx + 31, ry + 3, open ? 0xFF000000 | a.color : GuiDraw.TEXT_DIM, true);
            String sub = open ? Component.translatable("screen.dusklegion.ability_cost", a.cost, seconds(p, a)).getString()
                    : Component.translatable("screen.dusklegion.ability_locked", a.level).getString();
            small(g, sub, lx + 31, ry + 15, open ? GuiDraw.TEXT_DIM : 0xFFB06A5A, false);
            int at = barSlotOf(p, i);
            if (at >= 0) {
                String k = String.valueOf(at + 1);
                GuiDraw.slot(g, lx + 162, ry + 6, 12, true);
                g.drawString(font, k, lx + 168 - font.width(k) / 2, ry + 8, GuiDraw.EMBER_HOT, false);
            }
        }
        // the chosen art
        int dx = left + 200, dy = top + 32;
        GuiDraw.well(g, dx, dy, 106, 166);
        Ability a = all[chosen];
        boolean open = a.unlocked(p.level());
        GuiDraw.slot(g, dx + 35, dy + 5, 36, open);
        GuiDraw.icon(g, Ability.ICON_BASE + chosen, dx + 37, dy + 7, 32);
        if (!open) {
            g.fill(dx + 37, dy + 7, dx + 69, dy + 39, 0xA0000000);
        }
        GuiDraw.centered(g, font, Component.translatable("ability.dusklegion." + a.id).withStyle(ChatFormatting.BOLD), dx + 53, dy + 45,
                0xFF000000 | a.color);
        String state = open ? Component.translatable("screen.dusklegion.ability_cost", a.cost, seconds(p, a)).getString()
                : Component.translatable("screen.dusklegion.ability_locked", a.level).getString();
        int sw = Math.round(font.width(state) * 0.75F);
        small(g, state, dx + 53 - sw / 2, dy + 57, open ? 0xFFB8A9FF : 0xFFB06A5A, false);
        int ty = dy + 68;
        for (FormattedCharSequence line : font.split(Component.translatable("ability.dusklegion." + a.id + ".desc"), 128)) {
            g.pose().pushPose();
            g.pose().translate(dx + 6, ty, 0);
            g.pose().scale(0.75F, 0.75F, 1.0F);
            g.drawString(font, line, 0, 0, GuiDraw.TEXT, false);
            g.pose().popPose();
            ty += 8;
        }
        // the bar: click a slot to put the chosen art there (click it again to take it off)
        small(g, Component.translatable("screen.dusklegion.ability_bar").getString(), dx + 6, dy + 126, GuiDraw.EMBER_HOT, false);
        for (int k = 0; k < Ability.SLOTS; k++) {
            int sx = dx + 7 + k * 24, sy = dy + 134;
            boolean hover = open && hit(mx, my, sx, sy, 21, 21);
            GuiDraw.slot(g, sx, sy, 21, hover);
            Ability in = Ability.byIndex(p.slots() == null ? -1 : p.slots()[k]);
            if (in != null) {
                GuiDraw.icon(g, Ability.ICON_BASE + in.ordinal(), sx + 2, sy + 2, 17);
            }
            g.pose().pushPose();
            g.pose().translate(sx + 16, sy + 14.5F, 0);
            g.pose().scale(0.5F, 0.5F, 1.0F);
            g.drawString(font, String.valueOf(k + 1), 0, 0, GuiDraw.EMBER_HOT, true);
            g.pose().popPose();
        }
        Component hint = Component.translatable("screen.dusklegion.ability_hint", BindClient.BIND.getTranslatedKeyMessage());
        int hw = Math.round(font.width(hint) * 0.75F);
        g.pose().pushPose();
        g.pose().translate(dx + 53 - hw / 2.0F, dy + 158, 0);
        g.pose().scale(0.75F, 0.75F, 1.0F);
        g.drawString(font, hint, 0, 0, GuiDraw.TEXT_DIM, false);
        g.pose().popPose();
    }

    private static int barSlotOf(ProfilePacket p, int ability) {
        if (p.slots() != null) {
            for (int k = 0; k < p.slots().length; k++) {
                if (p.slots()[k] == ability) {
                    return k;
                }
            }
        }
        return -1;
    }

    private static String seconds(ProfilePacket p, Ability a) {
        int t = p.cooldowns() != null && a.ordinal() < p.cooldowns().length ? p.cooldowns()[a.ordinal()] : a.cooldown;
        return String.format(java.util.Locale.ROOT, t % 20 == 0 ? "%.0f" : "%.1f", t / 20.0F);
    }

    private boolean abilitiesClick(ProfilePacket p, double mx, double my) {
        int lx = left + 14, ly = top + 32;
        for (int i = 0; i < Ability.values().length; i++) {
            if (hit(mx, my, lx + 3, ly + 4 + i * 27, 174, 25)) {
                chosen = i;
                click();
                return true;
            }
        }
        int dx = left + 200, dy = top + 32;
        Ability a = Ability.values()[chosen];
        if (!a.unlocked(p.level())) {
            return false;
        }
        for (int k = 0; k < Ability.SLOTS; k++) {
            if (hit(mx, my, dx + 7 + k * 24, dy + 134, 21, 21)) {
                boolean already = p.slots() != null && p.slots()[k] == chosen;
                DLNetwork.sendToServer(new ActionPacket(ActionPacket.EQUIP, k | (already ? 0 : (chosen + 1) << 2), ActionPacket.NONE));
                click();
                return true;
            }
        }
        return false;
    }

    // ------------------------------------------------------------------------------------------ guide

    private void guide(GuiGraphics g) {
        Font font = this.font;
        int x = left + 18, y = top + 34;
        GuiDraw.well(g, left + 12, top + 30, W - 24, H - 42);
        String[] keys = {"climb", "bind", "legion", "ranks", "stats"};
        for (String k : keys) {
            g.drawString(font, Component.translatable("guide.dusklegion." + k + ".head"), x, y, GuiDraw.EMBER_HOT, true);
            y += 11;
            for (FormattedCharSequence l : font.split(Component.translatable("guide.dusklegion." + k,
                    BindClient.BIND.getTranslatedKeyMessage(), BindClient.TOGGLE.getTranslatedKeyMessage()), W - 40)) {
                g.pose().pushPose();
                g.drawString(font, l, x + 4, y, GuiDraw.TEXT, false);
                g.pose().popPose();
                y += 10;
            }
            y += 4;
        }
    }

    // ------------------------------------------------------------------------------------------ input

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button != 0) {
            return super.mouseClicked(mx, my, button);
        }
        // tabs
        int tx = left + W - 14;
        for (int i = TABS.length - 1; i >= 0; i--) {
            int tw = font.width(Component.translatable("screen.dusklegion.tab." + TABS[i])) + 12;
            tx -= tw;
            if (mx >= tx && mx < tx + tw && my >= top + 7 && my < top + 21) {
                tab = i;
                click();
                return true;
            }
            tx -= 3;
        }
        ProfilePacket p = ClientState.profile;
        if (p == null) {
            return super.mouseClicked(mx, my, button);
        }
        if (tab == 2) {
            if (abilitiesClick(p, mx, my)) {
                return true;
            }
        } else if (tab == 0) {
            int sx = left + 136, sy = top + 34;
            for (int i = 0; i < Stat.values().length; i++) {
                int bx = sx + 140, by = sy + 22 + i * 27 + 1;
                if (p.points() > 0 && mx >= bx && mx < bx + 16 && my >= by && my < by + 16) {
                    DLNetwork.sendToServer(new ActionPacket(ActionPacket.SPEND, i, ActionPacket.NONE));
                    click();
                    return true;
                }
            }
        } else if (tab == 1) {
            List<LegionPacket.Entry> all = ClientState.legion;
            int gx = left + 16, gy = top + 32;
            for (int i = 0; i < 10; i++) {
                int idx = page * 10 + i;
                if (idx >= all.size()) {
                    break;
                }
                int cx = gx + (i % 5) * 58, cy = gy + (i / 5) * 67;
                if (mx >= cx && mx < cx + 54 && my >= cy && my < cy + 64) {
                    UUID id = all.get(idx).id();
                    selected = id.equals(selected) ? null : id;
                    releaseArmed = -1000L;
                    click();
                    return true;
                }
            }
            int pages = Math.max(1, (all.size() + 9) / 10);
            if (pages > 1 && my >= top + 164 && my < top + 178) {
                if (mx >= left + W / 2 - 40 && mx < left + W / 2 - 26 && page > 0) {
                    page--;
                    click();
                    return true;
                }
                if (mx >= left + W / 2 + 26 && mx < left + W / 2 + 40 && page < pages - 1) {
                    page++;
                    click();
                    return true;
                }
            }
            int by = top + H - 24;
            LegionPacket.Entry sel = find(selected);
            int bx = left + W - 16;
            if (sel != null) {
                long now = ClientState.now();
                boolean armed = now - releaseArmed < 60;
                Component rel = Component.translatable(armed ? "screen.dusklegion.confirm" : "screen.dusklegion.release");
                int w1 = font.width(rel) + 12;
                if (hit(mx, my, bx - w1, by - 3, w1, 15)) {
                    if (armed) {
                        DLNetwork.sendToServer(new ActionPacket(ActionPacket.RELEASE, 0, sel.id()));
                        selected = null;
                    } else {
                        releaseArmed = now;
                    }
                    click();
                    return true;
                }
                Component act = Component.translatable(sel.deployed() ? "screen.dusklegion.dismiss" : "screen.dusklegion.summon");
                int w2 = font.width(act) + 12;
                if (hit(mx, my, bx - w1 - 4 - w2, by - 3, w2, 15)) {
                    DLNetwork.sendToServer(new ActionPacket(sel.deployed() ? ActionPacket.DISMISS : ActionPacket.SUMMON, 0, sel.id()));
                    click();
                    return true;
                }
            } else {
                Component d = Component.translatable("screen.dusklegion.dismiss_all");
                int w1 = font.width(d) + 12;
                if (hit(mx, my, bx - w1, by - 3, w1, 15)) {
                    DLNetwork.sendToServer(new ActionPacket(ActionPacket.DISMISS_ALL, 0, ActionPacket.NONE));
                    click();
                    return true;
                }
                Component s = Component.translatable("screen.dusklegion.summon_all");
                int w2 = font.width(s) + 12;
                if (hit(mx, my, bx - w1 - 4 - w2, by - 3, w2, 15)) {
                    DLNetwork.sendToServer(new ActionPacket(ActionPacket.SUMMON_ALL, 0, ActionPacket.NONE));
                    click();
                    return true;
                }
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (BindClient.LEGION.matches(key, scan)) {
            onClose();
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    private static boolean hit(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private void click() {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(DLSounds.UI_CLICK.get(), 1.0F, 0.4F));
    }

    /** A shadow's name centred on its card: shrunk a little to fit, and cut with an ellipsis only if it still does not. */
    private void cardName(GuiGraphics g, String name, int centre, int y) {
        float room = 50.0F;
        float scale = Mth.clamp(room / Math.max(1, font.width(name)), 0.58F, 0.75F);
        String shown = name;
        if (font.width(shown) * scale > room) {
            shown = font.plainSubstrByWidth(name, (int) (room / scale) - font.width("..")) + "..";
        }
        g.pose().pushPose();
        g.pose().translate(centre - font.width(shown) * scale / 2.0F, y + (0.75F - scale) * 6.0F, 0);
        g.pose().scale(scale, scale, 1.0F);
        g.drawString(font, shown, 0, 0, GuiDraw.TEXT, false);
        g.pose().popPose();
    }

    private void small(GuiGraphics g, String s, int x, int y, int color, boolean rightAlign) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(0.75F, 0.75F, 1.0F);
        g.drawString(font, s, rightAlign ? -font.width(s) : 0, 0, color, false);
        g.pose().popPose();
    }

    private void button(GuiGraphics g, int x, int y, int w, String s, boolean on, int mx, int my) {
        boolean h = on && hit(mx, my, x, y, w, 14);
        g.fill(x, y, x + w, y + 14, on ? (h ? 0xFF6B4A2A : 0xFF3A2A1E) : 0xFF1E1A20);
        g.fill(x, y, x + w, y + 1, on ? GuiDraw.EMBER : 0xFF3A3236);
        g.drawString(font, s, x + w / 2 - font.width(s) / 2, y + 3, on ? GuiDraw.EMBER_HOT : 0xFF5A5258, false);
    }

    /** A text button, right-aligned at x; returns its left edge. */
    private int textButton(GuiGraphics g, int right, int y, Component label, boolean on, int mx, int my, int color) {
        int w = font.width(label) + 12;
        int x = right - w;
        boolean h = on && hit(mx, my, x, y - 3, w, 15);
        g.fill(x, y - 3, right, y + 12, on ? (h ? 0xFF4A3424 : 0xFF2A201A) : 0xFF1A1619);
        g.fill(x, y - 3, right, y - 2, on ? (h ? GuiDraw.EMBER_HOT : GuiDraw.BRONZE) : 0xFF3A3236);
        g.fill(x, y + 11, right, y + 12, 0xFF0A080B);
        g.drawString(font, label, x + 6, y, on ? color : 0xFF5A5258, true);
        return x;
    }
}
