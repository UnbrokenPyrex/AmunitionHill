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
    private static final int W = 320, H = 230;
    private static final String[] TABS = {"ascension", "legion", "abilities", "quests", "guide"};
    private static final int TAB_PAD = 10;
    private static int tab;
    private int left, top;
    private int page;
    private UUID selected;
    private long releaseArmed = -1000L;
    private final Map<UUID, Entity> previews = new HashMap<>();
    private long previewVersion = -1;
    private net.minecraft.client.gui.components.EditBox renaming;
    private UUID renamingId;
    private int guideScroll;
    /** The kind whose stack is open in the legion grid (null: the whole legion, alike shadows stacked). */
    private String openType;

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
        int tx = left + W - 14;
        for (int i = TABS.length - 1; i >= 0; i--) {
            Component label = Component.translatable("screen.dusklegion.tab." + TABS[i]);
            int tw = font.width(label) + TAB_PAD;
            tx -= tw;
            boolean hover = mx >= tx && mx < tx + tw && my >= top + 7 && my < top + 21;
            if (i == tab) {
                g.fill(tx, top + 7, tx + tw, top + 21, 0xA0201A22);
                g.fill(tx, top + 20, tx + tw, top + 21, GuiDraw.EMBER);
            } else if (hover) {
                g.fill(tx, top + 7, tx + tw, top + 21, 0x60201A22);
            }
            g.drawString(font, label, tx + TAB_PAD / 2, top + 10, i == tab ? GuiDraw.TEXT : GuiDraw.TEXT_DIM, true);
            tx -= 3;
        }
        // the mod's name, in the room the tabs leave (smaller if it must be)
        Component name = Component.translatable("screen.dusklegion.title").withStyle(ChatFormatting.BOLD);
        float fit = Math.min(1.0F, (tx - 4 - (left + 14)) / (float) Math.max(1, font.width(name)));
        if (fit >= 0.6F) {
            g.pose().pushPose();
            g.pose().translate(left + 14, top + 11 + (1.0F - fit) * 4.0F, 0);
            g.pose().scale(fit, fit, 1.0F);
            g.drawString(font, name, 0, 0, GuiDraw.EMBER_HOT, true);
            g.pose().popPose();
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
            case 3 -> quests(g, p);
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

    private static final int CARD_Y = 46;

    /** A card in the legion grid: one shadow, a stack of shadows of one kind, or (first, in an open stack) the way back. */
    private record Card(List<LegionPacket.Entry> members, boolean back) {
        LegionPacket.Entry lead() {
            return members.get(0);
        }

        boolean stack() {
            return !back && members.size() > 1;
        }
    }

    private static final java.util.Comparator<LegionPacket.Entry> STRONGEST = java.util.Comparator
            .comparingInt(LegionPacket.Entry::rank).reversed()
            .thenComparing(java.util.Comparator.comparingInt(LegionPacket.Entry::kills).reversed());

    /** The legion as cards: shadows of the same kind stacked together; inside an open stack, each of them (strongest first). */
    private List<Card> cards() {
        List<LegionPacket.Entry> all = ClientState.legion;
        List<Card> out = new java.util.ArrayList<>();
        if (openType != null) {
            List<LegionPacket.Entry> members = new java.util.ArrayList<>();
            for (LegionPacket.Entry e : all) {
                if (e.type().equals(openType)) {
                    members.add(e);
                }
            }
            if (members.size() > 1) {
                members.sort(STRONGEST);
                out.add(new Card(members, true));
                for (LegionPacket.Entry e : members) {
                    out.add(new Card(List.of(e), false));
                }
                return out;
            }
            openType = null;
        }
        java.util.LinkedHashMap<String, List<LegionPacket.Entry>> kinds = new java.util.LinkedHashMap<>();
        for (LegionPacket.Entry e : all) {
            kinds.computeIfAbsent(e.type(), k -> new java.util.ArrayList<>()).add(e);
        }
        for (List<LegionPacket.Entry> members : kinds.values()) {
            members.sort(STRONGEST);
            out.add(new Card(members, false));
        }
        return out;
    }

    private void legion(GuiGraphics g, ProfilePacket p, int mx, int my, float pt) {
        Font font = this.font;
        List<LegionPacket.Entry> all = ClientState.legion;
        if (previewVersion != ClientState.legionVersion) {
            previewVersion = ClientState.legionVersion;
        }
        // the stance row
        int sx = left + 16, sy = top + 29;
        small(g, Component.translatable("screen.dusklegion.stance").getString(), sx, sy + 4, GuiDraw.TEXT_DIM, false);
        sx += 34;
        com.dusklegion.shadow.Stance cur = com.dusklegion.shadow.Stance.byIndex(p.stance());
        Component tip = null;
        for (com.dusklegion.shadow.Stance st : com.dusklegion.shadow.Stance.values()) {
            Component label = Component.translatable("stance.dusklegion." + st.id + ".short");
            int w = font.width(label) + 10;
            boolean on = st == cur;
            boolean hover = hit(mx, my, sx, sy, w, 13);
            g.fill(sx, sy, sx + w, sy + 13, on ? 0xC0241B1A : hover ? 0x90201A22 : 0x60120F13);
            g.fill(sx, sy + 12, sx + w, sy + 13, on ? st.color : 0x403A3034);
            g.drawString(font, label, sx + 5, sy + 3, on ? st.color : hover ? GuiDraw.TEXT : GuiDraw.TEXT_DIM, false);
            if (hover) {
                tip = Component.translatable("stance.dusklegion." + st.id + ".desc");
            }
            sx += w + 3;
        }
        String counts = Component.translatable("screen.dusklegion.legion_line", p.field(), p.capacity(), p.legionSize()).getString();
        int gx = left + 16, gy = top + CARD_Y;
        if (all.isEmpty()) {
            GuiDraw.well(g, gx, gy, W - 32, 132);
            List<FormattedCharSequence> lines = font.split(Component.translatable(p.canBind() ? "screen.dusklegion.empty"
                    : "screen.dusklegion.empty_locked", com.dusklegion.config.DLConfig.COMMON.bindUnlockLevel.get()), W - 80);
            int ly = gy + 60 - lines.size() * 5;
            for (FormattedCharSequence l : lines) {
                g.drawString(font, l, left + W / 2 - font.width(l) / 2, ly, GuiDraw.TEXT_DIM, false);
                ly += 11;
            }
        }
        int perPage = 10;
        List<Card> cards = cards();
        int pages = Math.max(1, (cards.size() + perPage - 1) / perPage);
        page = Mth.clamp(page, 0, pages - 1);
        LegionPacket.Entry hovered = null;
        Card hoveredStack = null;
        for (int i = 0; i < perPage; i++) {
            int idx = page * perPage + i;
            if (idx >= cards.size()) {
                break;
            }
            Card card = cards.get(idx);
            LegionPacket.Entry e = card.lead();
            int cx = gx + (i % 5) * 58, cy = gy + (i / 5) * 67;
            boolean hover = mx >= cx && mx < cx + 54 && my >= cy && my < cy + 64;
            if (card.back()) {
                // the way back out of a stack
                g.fill(cx, cy, cx + 54, cy + 64, hover ? 0xD01C1719 : 0xC0120F13);
                g.fill(cx, cy, cx + 54, cy + 1, 0xFF3A3034);
                g.fill(cx, cy + 63, cx + 54, cy + 64, 0xFF3A3034);
                g.fill(cx, cy, cx + 1, cy + 64, 0xFF3A3034);
                g.fill(cx + 53, cy, cx + 54, cy + 64, 0xFF3A3034);
                g.pose().pushPose();
                g.pose().translate(cx + 27, cy + 14, 0);
                g.pose().scale(2.0F, 2.0F, 1.0F);
                g.drawString(font, "<", -font.width("<") / 2, 0, hover ? GuiDraw.EMBER_HOT : GuiDraw.TEXT_DIM, false);
                g.pose().popPose();
                cardName(g, Component.translatable("screen.dusklegion.stack_back").getString(), cx + 27, cy + 44);
                if (hover) {
                    tip = Component.translatable("screen.dusklegion.stack_back_tip");
                }
                continue;
            }
            boolean stack = card.stack();
            boolean sel = !stack && e.id().equals(selected);
            if (hover) {
                if (stack) {
                    hoveredStack = card;
                } else {
                    hovered = e;
                }
            }
            if (stack) {
                // the cards behind it, like a deck
                g.fill(cx + 4, cy - 3, cx + 57, cy + 60, 0xA00C0A0D);
                g.fill(cx + 4, cy - 3, cx + 57, cy - 2, 0xFF3A3034);
                g.fill(cx + 56, cy - 3, cx + 57, cy + 60, 0xFF3A3034);
                g.fill(cx + 2, cy - 1, cx + 55, cy + 62, 0xB0100D11);
                g.fill(cx + 2, cy - 1, cx + 55, cy, 0xFF4A3E36);
                g.fill(cx + 54, cy - 1, cx + 55, cy + 62, 0xFF4A3E36);
            }
            g.fill(cx, cy, cx + 54, cy + 64, sel ? 0xE0241B1A : hover ? 0xD01C1719 : 0xC0120F13);
            int out = 0;
            float hp = 0.0F, hpMax = 0.0F;
            for (LegionPacket.Entry m : card.members()) {
                out += m.deployed() ? 1 : 0;
                hp += m.health();
                hpMax += m.maxHealth();
            }
            int edge = sel ? GuiDraw.EMBER : e.deployed() || (stack && out > 0) ? (e.submerged() ? 0xFF6C5AB0 : 0xFF8A6A40) : 0xFF3A3034;
            g.fill(cx, cy, cx + 54, cy + 1, edge);
            g.fill(cx, cy + 63, cx + 54, cy + 64, edge);
            g.fill(cx, cy, cx + 1, cy + 64, edge);
            g.fill(cx + 53, cy, cx + 54, cy + 64, edge);
            // likeness (dim while it waits in your shadow)
            Entity like = preview(e);
            if (like instanceof LivingEntity le) {
                float size = Math.max(le.getBbHeight(), le.getBbWidth() * 1.2F);
                int scale = (int) Mth.clamp(36.0F / Math.max(0.3F, size), 6.0F, 40.0F);
                g.enableScissor(cx + 1, cy + 1, cx + 53, cy + 49);
                InventoryScreen.renderEntityInInventoryFollowsMouse(g, cx + 27, cy + 45, scale, cx + 27 - mx, cy + 22 - my, le);
                g.disableScissor();
                if (e.submerged()) {
                    g.fill(cx + 1, cy + 1, cx + 53, cy + 49, 0x50100C1C);
                }
            }
            // rank pips
            for (int r = 0; r < 5; r++) {
                GuiDraw.diamond(g, cx + 7 + r * 5, cy + 6, 1.8F, r <= e.rank() ? 0xFFE9873A : 0xFF3A3034);
            }
            // its calling: a letter in the calling's colour
            g.pose().pushPose();
            g.pose().translate(0, 0, 300);
            callingBadge(g, cx + 3, cy + 11, e.calling());
            g.pose().popPose();
            cardName(g, stack ? e.name() : e.given(), cx + 27, cy + 50);
            if (stack) {
                // how many, and how they stand together
                String n = "\u00D7" + card.members().size();
                int nw = font.width(n);
                // over the likeness (it is drawn nearer the eye than flat text)
                g.pose().pushPose();
                g.pose().translate(0, 0, 300);
                g.fill(cx + 52 - nw - 4, cy + 2, cx + 52, cy + 12, 0xD0120F13);
                g.drawString(font, n, cx + 50 - nw, cy + 3, GuiDraw.EMBER_HOT, true);
                GuiDraw.bar(g, cx + 4, cy + 59, 46, 2, hp / Math.max(1.0F, hpMax), out > 0 ? 0xFFE07A6A : 0xFF8A5A5A, out > 0 ? 0xFFB8403A : 0xFF5A3A3A);
                if (out > 0) {
                    small(g, Component.translatable("screen.dusklegion.stack_out", out).getString(), cx + 4, cy + 13, 0xFFFFC46B, false);
                }
                g.pose().popPose();
                continue;
            }
            if (e.restTicks() > 0) {
                small(g, Component.translatable("screen.dusklegion.reforming", (e.restTicks() + 19) / 20).getString(), cx + 4, cy + 57, 0xFF9C9087, false);
            } else {
                GuiDraw.bar(g, cx + 4, cy + 59, 46, 2, e.health() / Math.max(1.0F, e.maxHealth()),
                        e.deployed() ? 0xFFE07A6A : 0xFF8A5A5A, e.deployed() ? 0xFFB8403A : 0xFF5A3A3A);
            }
            // its way to the next rank: a thin brass line under the health bar
            int[] rk = com.dusklegion.data.Progression.RANK_KILLS;
            int r0 = Mth.clamp(e.rank(), 0, rk.length - 1);
            float toward = r0 + 1 < rk.length ? (e.kills() - rk[r0]) / (float) Math.max(1, rk[r0 + 1] - rk[r0]) : 1.0F;
            g.fill(cx + 4, cy + 61, cx + 50, cy + 62, 0x60000000);
            g.fill(cx + 4, cy + 61, cx + 4 + Math.round(46 * Mth.clamp(toward, 0.0F, 1.0F)), cy + 62,
                    r0 + 1 < rk.length ? 0xFFC9A052 : GuiDraw.EMBER_HOT);
            if (e.deployed()) {
                GuiDraw.diamond(g, cx + 48, cy + 6, 2.5F, e.temp() ? GuiDraw.EMBER_HOT : e.submerged() ? 0xFF9C8BFF : 0xFFFFC46B);
            }
        }
        if (pages > 1) {
            // the pager sits at the end of the stance row
            String pg = (page + 1) + "/" + pages;
            int px = left + W - 16 - 14;
            button(g, px, sy, 14, ">", page < pages - 1, mx, my);
            g.drawString(font, pg, px - 4 - font.width(pg), sy + 3, GuiDraw.TEXT_DIM, false);
            button(g, px - 8 - font.width(pg) - 14, sy, 14, "<", page > 0, mx, my);
        }
        // the selected shadow: what it is, its art and gift, and its orders
        LegionPacket.Entry sel = find(selected);
        int by = top + H - 44;
        g.fill(left + 12, by - 5, left + W - 12, by - 4, 0x60B08A5A);
        if (sel != null) {
            String nk = "nature.dusklegion." + sel.nature().replace(':', '.');
            if (renaming == null || !sel.id().equals(renamingId)) {
                g.drawString(font, sel.given(), left + 16, by, GuiDraw.TEXT, true);
                if (hit(mx, my, left + 16, by - 1, font.width(sel.given()), 10)) {
                    tip = Component.translatable("screen.dusklegion.rename_hint");
                }
            }
            int next = sel.rank() < 4 ? Progression.RANK_KILLS[sel.rank() + 1] : -1;
            String rank = Component.translatable("rank.dusklegion." + Progression.RANKS[sel.rank()]).getString();
            String state = Component.translatable(sel.restTicks() > 0 ? "screen.dusklegion.state_reforming" : sel.temp() ? "screen.dusklegion.state_arisen"
                    : sel.submerged() ? "screen.dusklegion.state_shadow" : sel.deployed() ? "screen.dusklegion.state_out" : "screen.dusklegion.state_rest").getString();
            String info = sel.name() + " · " + rank + " · " + Component.translatable("screen.dusklegion.kills", sel.kills()).getString()
                    + (next > 0 ? " (" + next + ")" : "") + " · " + Math.round(sel.health()) + "/" + Math.round(sel.maxHealth()) + " ♥ · " + state;
            int chipW = callingChip(g, left + 16, by + 9, sel.calling(), sel.calling() == sel.natural(), mx, my);
            small(g, info, left + 16 + chipW + 3, by + 10, GuiDraw.TEXT_DIM, false);
            if (hit(mx, my, left + 16, by + 8, chipW, 9)) {
                tip = callingTip(sel.calling(), sel.calling() == sel.natural(), true);
            }
            tip = natureLine(g, "screen.dusklegion.art", nk + ".art", left + 16, by + 19, 0xFFE9873A, mx, my, tip);
            tip = natureLine(g, "screen.dusklegion.gift", nk + ".gift", left + 16, by + 28, 0xFF9C8BFF, mx, my, tip);
            // orders, right to left
            int bx = left + W - 16;
            long now = ClientState.now();
            boolean armed = now - releaseArmed < 60;
            bx = textButton(g, bx, by - 1, Component.translatable(armed ? "screen.dusklegion.confirm" : "screen.dusklegion.release"), true, mx, my,
                    armed ? 0xFFE07A6A : GuiDraw.TEXT_DIM) - 4;
            bx = textButton(g, bx, by - 1, Component.translatable(sel.deployed() ? "screen.dusklegion.dismiss" : "screen.dusklegion.summon"),
                    sel.deployed() || sel.restTicks() == 0, mx, my, GuiDraw.EMBER_HOT) - 4;
            if (sel.submerged() && sel.restTicks() == 0) {
                bx = textButton(g, bx, by - 1, Component.translatable("screen.dusklegion.rise"), true, mx, my, 0xFF9C8BFF) - 4;
            }
            // the gift's button gives way to the gun's while there is a gun to hand over or take back
            Component armLabel = armLabel(sel);
            if (armLabel != null) {
                textButton(g, bx, by - 1, armLabel, true, mx, my, 0xFF9AD06A);
            } else {
                textButton(g, bx, by - 1, Component.translatable("screen.dusklegion.use_gift"), sel.restTicks() == 0, mx, my, 0xFFB8A9FF);
            }
        } else if (openType != null && !cards.isEmpty() && cards.get(0).back()) {
            Card st = cards.get(0);
            int out = 0, ready = 0;
            for (LegionPacket.Entry m : st.members()) {
                out += m.deployed() ? 1 : 0;
                ready += !m.deployed() && m.restTicks() == 0 ? 1 : 0;
            }
            int bx = left + W - 16;
            bx = textButton(g, bx, by - 1, Component.translatable("screen.dusklegion.dismiss_these"), out > 0, mx, my, GuiDraw.TEXT_DIM);
            textButton(g, bx - 4, by - 1, Component.translatable("screen.dusklegion.summon_these"), ready > 0, mx, my, GuiDraw.EMBER_HOT);
            g.drawString(font, st.lead().name() + " \u00D7" + st.members().size(), left + 16, by, GuiDraw.TEXT, true);
            small(g, Component.translatable("screen.dusklegion.stack_line", out, st.members().size() - out).getString(), left + 16, by + 12, GuiDraw.TEXT_DIM, false);
            small(g, Component.translatable("screen.dusklegion.stack_hint").getString(), left + 16, by + 20, GuiDraw.TEXT_DIM, false);
            small(g, Component.translatable("screen.dusklegion.calling_all").getString(), left + 16, by + 30, GuiDraw.TEXT_DIM, false);
            int cx0 = left + 16 + (int) (font.width(Component.translatable("screen.dusklegion.calling_all").getString()) * 0.75F) + 4;
            int cw = callingChip(g, cx0, by + 29, st.lead().calling(), st.lead().calling() == st.lead().natural(), mx, my);
            if (hit(mx, my, cx0, by + 28, cw, 9)) {
                tip = callingTip(st.lead().calling(), st.lead().calling() == st.lead().natural(), true);
            }
        } else {
            int bx = left + W - 16;
            bx = textButton(g, bx, by - 1, Component.translatable("screen.dusklegion.dismiss_all"), p.deployed() > 0, mx, my, GuiDraw.TEXT_DIM);
            textButton(g, bx - 4, by - 1, Component.translatable("screen.dusklegion.summon_all"), p.legionSize() > p.deployed(), mx, my, GuiDraw.EMBER_HOT);
            g.drawString(font, counts, left + 16, by, GuiDraw.TEXT, true);
            int ty = by + 12;
            for (FormattedCharSequence l : font.split(Component.translatable("screen.dusklegion.legion_hint", BindClient.BIND.getTranslatedKeyMessage()),
                    (int) ((W - 36) / 0.75F))) {
                g.pose().pushPose();
                g.pose().translate(left + 16, ty, 0);
                g.pose().scale(0.75F, 0.75F, 1.0F);
                g.drawString(font, l, 0, 0, GuiDraw.TEXT_DIM, false);
                g.pose().popPose();
                ty += 8;
            }
        }
        if (hoveredStack != null && tip == null) {
            LegionPacket.Entry lead = hoveredStack.lead();
            int out = 0;
            for (LegionPacket.Entry m : hoveredStack.members()) {
                out += m.deployed() ? 1 : 0;
            }
            List<Component> lines = new java.util.ArrayList<>();
            lines.add(Component.literal(lead.name() + " \u00D7" + hoveredStack.members().size()).withStyle(ChatFormatting.GOLD));
            lines.add(Component.translatable("screen.dusklegion.stack_line", out, hoveredStack.members().size() - out).withStyle(ChatFormatting.GRAY));
            lines.add(Component.translatable("screen.dusklegion.stack_best", lead.given(),
                    Component.translatable("rank.dusklegion." + Progression.RANKS[Mth.clamp(lead.rank(), 0, Progression.RANKS.length - 1)])).withStyle(ChatFormatting.GRAY));
            lines.add(Component.translatable("screen.dusklegion.stack_open").withStyle(ChatFormatting.DARK_GRAY));
            g.renderComponentTooltip(font, lines, mx, my);
        } else if (hovered != null && tip == null) {
            List<Component> lines = new java.util.ArrayList<>();
            lines.add(Component.literal(hovered.given()).withStyle(ChatFormatting.GOLD));
            lines.add(Component.literal(hovered.name()).withStyle(ChatFormatting.GRAY));
            com.dusklegion.nature.Nature n = com.dusklegion.nature.Natures.byKey(hovered.nature());
            String nk = "nature.dusklegion." + hovered.nature().replace(':', '.');
            lines.add(Component.translatable("screen.dusklegion.art").append(": ").append(Component.translatable(nk + ".art")).withStyle(ChatFormatting.GOLD));
            lines.add(Component.translatable("screen.dusklegion.gift").append(": ").append(Component.translatable(nk + ".gift"))
                    .withStyle(ChatFormatting.LIGHT_PURPLE));
            if (n != null) {
                lines.add(Component.translatable("temper.dusklegion." + n.temper()).withStyle(ChatFormatting.DARK_GRAY));
            }
            g.renderComponentTooltip(font, lines, mx, my);
        } else if (tip != null) {
            g.renderTooltip(font, font.split(tip, 220), mx, my);
        }
    }

    /** "ART  Name - what it does", cut to the line; the whole of it on hover. */
    private Component natureLine(GuiGraphics g, String head, String key, int x, int y, int color, int mx, int my, Component tip) {
        Component h = Component.translatable(head);
        small(g, h.getString().toUpperCase(), x, y, color, false);
        int hx = x + 30;
        Component name = Component.translatable(key);
        Component desc = Component.translatable(key + ".desc");
        String line = name.getString() + " - " + desc.getString();
        int max = (int) ((W - 32 - 30) / 0.75F);
        String cut = line;
        if (font.width(cut) > max) {
            cut = font.plainSubstrByWidth(line, max - font.width("...")) + "...";
        }
        g.pose().pushPose();
        g.pose().translate(hx, y, 0);
        g.pose().scale(0.75F, 0.75F, 1.0F);
        int nw = font.width(name.getString());
        g.drawString(font, name.getString(), 0, 0, GuiDraw.TEXT, false);
        g.drawString(font, cut.length() > name.getString().length() ? cut.substring(name.getString().length()) : "", nw, 0, GuiDraw.TEXT_DIM, false);
        g.pose().popPose();
        if (hit(mx, my, x, y - 1, W - 32, 8)) {
            return Component.empty().append(name.copy().withStyle(ChatFormatting.GOLD)).append(": ").append(desc);
        }
        return tip;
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
        GuiDraw.well(g, lx, ly, 180, H - 40);
        int rh = rowH();
        for (int i = 0; i < all.length; i++) {
            Ability a = all[i];
            int ry = ly + 4 + i * rh;
            boolean open = a.unlocked(p.level());
            boolean sel = i == chosen;
            if (sel) {
                g.fill(lx + 3, ry, lx + 177, ry + rh - 2, 0x48E9873A);
                g.fill(lx + 3, ry, lx + 4, ry + rh - 2, GuiDraw.EMBER);
            } else if (hit(mx, my, lx + 3, ry, 174, rh - 2)) {
                g.fill(lx + 3, ry, lx + 177, ry + rh - 2, 0x24E9873A);
            }
            int box = rh - 6, icon = box - 4;
            GuiDraw.slot(g, lx + 6, ry + 1, box + 2, false);
            GuiDraw.icon(g, Ability.ICON_BASE + i, lx + 8, ry + 3, icon + 2);
            if (!open) {
                g.fill(lx + 8, ry + 3, lx + 10 + icon, ry + 5 + icon, 0xB0000000);
            }
            int tx = lx + box + 12;
            g.drawString(font, Component.translatable("ability.dusklegion." + a.id), tx, ry + (rh >= 24 ? 3 : 1), open ? 0xFF000000 | a.color : GuiDraw.TEXT_DIM, true);
            String sub = open ? Component.translatable("screen.dusklegion.ability_cost", a.cost, seconds(p, a)).getString()
                    : Component.translatable("screen.dusklegion.ability_locked", a.level).getString();
            small(g, sub, tx, ry + rh - (rh >= 24 ? 12 : 9), open ? GuiDraw.TEXT_DIM : 0xFFB06A5A, false);
            int at = barSlotOf(p, i);
            if (at >= 0) {
                String k = String.valueOf(at + 1);
                int ky = ry + (rh - 2 - 12) / 2;
                GuiDraw.slot(g, lx + 162, ky, 12, true);
                g.drawString(font, k, lx + 168 - font.width(k) / 2, ky + 2, GuiDraw.EMBER_HOT, false);
            }
        }
        // the chosen art
        int dx = left + 200, dy = top + 32;
        GuiDraw.well(g, dx, dy, 106, H - 40);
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
        small(g, Component.translatable("screen.dusklegion.ability_bar").getString(), dx + 6, dy + 152, GuiDraw.EMBER_HOT, false);
        for (int k = 0; k < Ability.SLOTS; k++) {
            int sx = dx + 7 + k * 24, sy = dy + 160;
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
        g.pose().translate(dx + 53 - hw / 2.0F, dy + 184, 0);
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

    /** Rows shrink to fit every art in the list. */
    private static int rowH() {
        return Math.min(27, (H - 48) / Ability.values().length);
    }

    private boolean abilitiesClick(ProfilePacket p, double mx, double my) {
        int lx = left + 14, ly = top + 32;
        int rh = rowH();
        for (int i = 0; i < Ability.values().length; i++) {
            if (hit(mx, my, lx + 3, ly + 4 + i * rh, 174, rh - 2)) {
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
            if (hit(mx, my, dx + 7 + k * 24, dy + 160, 21, 21)) {
                boolean already = p.slots() != null && p.slots()[k] == chosen;
                DLNetwork.sendToServer(new ActionPacket(ActionPacket.EQUIP, k | (already ? 0 : (chosen + 1) << 2), ActionPacket.NONE));
                click();
                return true;
            }
        }
        return false;
    }

    // ------------------------------------------------------------------------------------------ guide

    // ------------------------------------------------------------------------------------------ quests

    private static final int Q_CYAN = 0xFF5FD0FF, Q_PALE = 0xFFCDEFFF, Q_GREEN = 0xFF7CF0A0, Q_RED = 0xFFFF5A5A;

    private static final int Q_GOLD = 0xFFFFD27A;

    /** Today's three daily quests, in the System's own blue: each with its progress, its reward and how hard it is. */
    private void quests(GuiGraphics g, ProfilePacket p) {
        Font font = this.font;
        int x0 = left + 18, y0 = top + 33, x1 = left + W - 18, y1 = top + H - 10;
        SystemWindows.panel(g, x0, y0, x1, y1, Q_CYAN & 0xFFFFFF, 1.0F);
        int cx = left + W / 2;
        String head = Component.translatable("system.dusklegion.head.quest").getString();
        int hw = SystemWindows.spacedWidth(font, head) + 16, hx = cx - hw / 2;
        g.fill(hx, y0 + 6, hx + 11, y0 + 17, 0xFF101A2A);
        SystemWindows.outline(g, hx, y0 + 6, hx + 11, y0 + 17, Q_CYAN);
        g.drawString(font, "!", hx + 4, y0 + 8, Q_CYAN, false);
        SystemWindows.spaced(g, font, head, hx + 16, y0 + 8, Q_CYAN);
        g.fill(x0 + 10, y0 + 21, x1 - 10, y0 + 22, 0x785FD0FF);
        com.dusklegion.network.QuestPacket q = SystemWindows.currentQuest();
        if (q == null || !q.active() || q.quests().isEmpty()) {
            int ly = y0 + 70;
            for (FormattedCharSequence l : font.split(Component.translatable("screen.dusklegion.quest_none"), x1 - x0 - 40)) {
                g.drawString(font, l, cx - font.width(l) / 2, ly, Q_PALE, false);
                ly += 11;
            }
            return;
        }
        Component title = Component.translatable("screen.dusklegion.quests_title");
        g.drawString(font, title, cx - font.width(title) / 2, y0 + 25, Q_CYAN, true);
        int cy = y0 + 37, inner = x1 - x0 - 24;
        for (com.dusklegion.network.QuestPacket.Entry e : q.quests()) {
            boolean ok = e.done() || e.have() >= e.need();
            int accent = ok ? Q_GREEN : e.stars() >= 3 ? Q_GOLD : Q_CYAN;
            // the card: a faint box, its slot and category, the title and the count
            g.fill(x0 + 8, cy - 2, x1 - 8, cy + 38, 0x30101A2A);
            g.fill(x0 + 8, cy - 2, x0 + 9, cy + 38, 0xA0000000 | (accent & 0xFFFFFF));
            String tag = Component.translatable("quest.dusklegion.stars." + Math.max(1, Math.min(3, e.stars()))).getString() + "  \u00B7  "
                    + Component.translatable("quest.dusklegion.cat." + e.cat()).getString();
            small(g, tag.toUpperCase(java.util.Locale.ROOT), x0 + 13, cy, accent, false);
            String n = ok ? Component.translatable("screen.dusklegion.quest_done_mark").getString() : e.have() + " / " + e.need();
            small(g, n, x1 - 12, cy, ok ? Q_GREEN : Q_PALE, true);
            Component name = Component.translatable("quest.dusklegion." + e.id());
            g.drawString(font, (ok ? "\u2714 " : "") + name.getString(), x0 + 13, cy + 7, ok ? Q_GREEN : 0xFFFFFFFF, true);
            Component desc = Component.translatable("quest.dusklegion." + e.id() + ".desc", e.need(), e.arg());
            java.util.List<FormattedCharSequence> dl = font.split(desc, (int) ((inner - 4) / 0.75F));
            if (!dl.isEmpty()) {
                g.pose().pushPose();
                g.pose().translate(x0 + 13, cy + 17, 0);
                g.pose().scale(0.75F, 0.75F, 1.0F);
                g.drawString(font, dl.get(0), 0, 0, Q_PALE, false);
                g.pose().popPose();
            }
            // the bar
            int bx = x0 + 13, bw = inner - 2;
            g.fill(bx, cy + 25, bx + bw, cy + 27, 0x60000000);
            g.fill(bx, cy + 25, bx + Math.round(bw * Math.min(1.0F, e.have() / (float) Math.max(1, e.need()))), cy + 27, ok ? Q_GREEN : accent);
            // the reward: experience, then the item (or cash)
            StringBuilder rw = new StringBuilder(Component.translatable("screen.dusklegion.quest_reward_xp", e.xp()).getString());
            if (!e.item().isEmpty() && e.count() > 0) {
                net.minecraft.resources.ResourceLocation rl = net.minecraft.resources.ResourceLocation.tryParse(e.item());
                net.minecraft.world.item.Item item = rl == null ? null : net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(rl);
                if (item != null && item != net.minecraft.world.item.Items.AIR) {
                    net.minecraft.world.item.ItemStack st = e.tier() >= 0
                            ? com.dusklegion.item.GateSigilItem.of(item, com.dusklegion.gate.GateTier.byIndex(e.tier())) : new net.minecraft.world.item.ItemStack(item);
                    rw.append("   ").append(e.count()).append("\u00D7 ").append(st.getHoverName().getString());
                }
            }
            if (e.cash() > 0) {
                rw.append("   $").append(e.cash());
            }
            small(g, rw.toString(), x0 + 13, cy + 30, ok ? 0xFF6FAF85 : Q_GREEN, false);
            cy += 42;
        }
        int ly = cy - 1;
        g.fill(x0 + 10, ly - 3, x1 - 10, ly - 2, 0x405FD0FF);
        if (q.allDone()) {
            small(g, Component.translatable("screen.dusklegion.quests_all_done").getString(), x0 + 12, ly + 1, Q_GREEN, false);
        } else {
            long secs = SystemWindows.questTicksLeft() / 20L;
            String t = Component.translatable("screen.dusklegion.quests_time", String.format(java.util.Locale.ROOT, "%02d:%02d", secs / 60L, secs % 60L)).getString();
            small(g, t, x0 + 12, ly + 1, Q_PALE, false);
            small(g, Component.translatable("screen.dusklegion.quests_all").getString(), x0 + 12, ly + 9, Q_GREEN, false);
        }
        small(g, Component.translatable("screen.dusklegion.quests_days", q.days()).getString(), x1 - 12, ly + 1, Q_PALE, true);
        small(g, Component.translatable("screen.dusklegion.quests_nopenalty").getString(), x0 + 12, ly + 17, 0xFF8FB8D0, false);
    }

    private void guide(GuiGraphics g) {
        Font font = this.font;
        GuiDraw.well(g, left + 12, top + 30, W - 24, H - 42);
        int x = left + 18;
        int top0 = top + 34, bottom = top + H - 16;
        g.enableScissor(left + 13, top + 31, left + W - 13, top + H - 13);
        int y = top0 - guideScroll;
        String[] keys = {"climb", "bind", "legion", "stances", "callings", "bonds", "natures", "system", "gates", "gate_kinds", "beasts", "bosses", "mana", "war", "ranks", "stats"};
        for (String k : keys) {
            g.drawString(font, Component.translatable("guide.dusklegion." + k + ".head"), x, y, GuiDraw.EMBER_HOT, true);
            y += 11;
            for (FormattedCharSequence l : font.split(Component.translatable("guide.dusklegion." + k,
                    BindClient.BIND.getTranslatedKeyMessage(), BindClient.TOGGLE.getTranslatedKeyMessage()), W - 40)) {
                g.drawString(font, l, x + 4, y, GuiDraw.TEXT, false);
                y += 10;
            }
            y += 4;
            if (k.equals("callings")) {
                // each calling in its colour, with what it does
                for (com.dusklegion.shadow.Calling c : com.dusklegion.shadow.Calling.values()) {
                    callingBadge(g, x + 4, y, c.ordinal());
                    List<FormattedCharSequence> ls = font.split(Component.empty()
                            .append(Component.translatable("calling.dusklegion." + c.id).withStyle(s -> s.withColor(c.color & 0xFFFFFF)))
                            .append(": ").append(Component.translatable("calling.dusklegion." + c.id + ".desc")), W - 54);
                    for (FormattedCharSequence l : ls) {
                        g.drawString(font, l, x + 16, y, GuiDraw.TEXT, false);
                        y += 10;
                    }
                    y += 2;
                }
                y += 4;
            } else if (k.equals("bonds")) {
                // every Bond Art: found ones in gold with what they do
                int found = ClientState.profile == null ? 0 : ClientState.profile.bonds();
                for (com.dusklegion.shadow.Bonds.Bond b : com.dusklegion.shadow.Bonds.Bond.values()) {
                    boolean has = (found & (1 << b.ordinal())) != 0;
                    Component pair = b.b == null
                            ? Component.translatable("system.dusklegion.bond_pair_any", Component.translatable("calling.dusklegion." + b.a.id))
                            : Component.translatable("system.dusklegion.bond_pair", Component.translatable("calling.dusklegion." + b.a.id),
                            Component.translatable("calling.dusklegion." + b.b.id));
                    g.drawString(font, Component.empty().append(Component.translatable("bond.dusklegion." + b.id)
                            .withStyle(has ? ChatFormatting.GOLD : ChatFormatting.GRAY)).append(Component.literal("  ").append(pair)
                            .withStyle(ChatFormatting.DARK_AQUA)), x + 4, y, GuiDraw.TEXT, false);
                    y += 10;
                    if (has) {
                        for (FormattedCharSequence l : font.split(Component.translatable("bond.dusklegion." + b.id + ".desc"), W - 52)) {
                            g.drawString(font, l, x + 10, y, GuiDraw.TEXT_DIM, false);
                            y += 10;
                        }
                    }
                }
                y += 4;
            }
        }
        g.disableScissor();
        int total = y + guideScroll - top0;
        guideScroll = Mth.clamp(guideScroll, 0, Math.max(0, total - (bottom - top0)));
        if (total > bottom - top0) {
            float f = guideScroll / (float) Math.max(1, total - (bottom - top0));
            int bar = top0 + (int) (f * (bottom - top0 - 20));
            g.fill(left + W - 17, bar, left + W - 15, bar + 20, 0x80B08A5A);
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
            int tw = font.width(Component.translatable("screen.dusklegion.tab." + TABS[i])) + TAB_PAD;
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
            // stance row
            int sx = left + 16 + 34, sy = top + 29;
            for (com.dusklegion.shadow.Stance st : com.dusklegion.shadow.Stance.values()) {
                int w = font.width(Component.translatable("stance.dusklegion." + st.id + ".short")) + 10;
                if (hit(mx, my, sx, sy, w, 13)) {
                    DLNetwork.sendToServer(new ActionPacket(ActionPacket.STANCE, st.ordinal(), ActionPacket.NONE));
                    click();
                    return true;
                }
                sx += w + 3;
            }
            List<Card> cards = cards();
            int gx = left + 16, gy = top + CARD_Y;
            for (int i = 0; i < 10; i++) {
                int idx = page * 10 + i;
                if (idx >= cards.size()) {
                    break;
                }
                int cx = gx + (i % 5) * 58, cy = gy + (i / 5) * 67;
                if (mx >= cx && mx < cx + 54 && my >= cy && my < cy + 64) {
                    Card card = cards.get(idx);
                    releaseArmed = -1000L;
                    stopRenaming(false);
                    if (card.back()) {
                        openType = null;
                        page = 0;
                        selected = null;
                    } else if (card.stack()) {
                        openType = card.lead().type();
                        page = 0;
                        selected = null;
                    } else {
                        UUID id = card.lead().id();
                        selected = id.equals(selected) ? null : id;
                    }
                    click();
                    return true;
                }
            }
            int pages = Math.max(1, (cards.size() + 9) / 10);
            if (pages > 1 && my >= sy && my < sy + 14) {
                String pg = (page + 1) + "/" + pages;
                int px = left + W - 16 - 14;
                if (mx >= px && mx < px + 14 && page < pages - 1) {
                    page++;
                    click();
                    return true;
                }
                int lx = px - 8 - font.width(pg) - 14;
                if (mx >= lx && mx < lx + 14 && page > 0) {
                    page--;
                    click();
                    return true;
                }
            }
            int by = top + H - 44;
            LegionPacket.Entry sel = find(selected);
            int bx = left + W - 16;
            if (sel != null) {
                if (renaming == null && hit(mx, my, left + 16, by - 1, font.width(sel.given()), 10)) {
                    startRenaming(sel, by);
                    click();
                    return true;
                }
                if (hit(mx, my, left + 16, by + 8, chipWidth(sel.calling()), 9)) {
                    DLNetwork.sendToServer(new ActionPacket(ActionPacket.CALLING, nextCalling(sel.calling(), sel.rank()), sel.id()));
                    click();
                    return true;
                }
                long now = ClientState.now();
                boolean armed = now - releaseArmed < 60;
                Component rel = Component.translatable(armed ? "screen.dusklegion.confirm" : "screen.dusklegion.release");
                int w1 = font.width(rel) + 12;
                if (hit(mx, my, bx - w1, by - 4, w1, 15)) {
                    if (armed) {
                        DLNetwork.sendToServer(new ActionPacket(ActionPacket.RELEASE, 0, sel.id()));
                        selected = null;
                    } else {
                        releaseArmed = now;
                    }
                    click();
                    return true;
                }
                bx -= w1 + 4;
                Component act = Component.translatable(sel.deployed() ? "screen.dusklegion.dismiss" : "screen.dusklegion.summon");
                int w2 = font.width(act) + 12;
                if (hit(mx, my, bx - w2, by - 4, w2, 15)) {
                    DLNetwork.sendToServer(new ActionPacket(sel.deployed() ? ActionPacket.DISMISS : ActionPacket.SUMMON, 0, sel.id()));
                    click();
                    return true;
                }
                bx -= w2 + 4;
                if (sel.submerged() && sel.restTicks() == 0) {
                    int w3 = font.width(Component.translatable("screen.dusklegion.rise")) + 12;
                    if (hit(mx, my, bx - w3, by - 4, w3, 15)) {
                        DLNetwork.sendToServer(new ActionPacket(ActionPacket.RISE, 0, sel.id()));
                        click();
                        return true;
                    }
                    bx -= w3 + 4;
                }
                Component armLabel = armLabel(sel);
                if (armLabel != null) {
                    int w5 = font.width(armLabel) + 12;
                    if (hit(mx, my, bx - w5, by - 4, w5, 15)) {
                        DLNetwork.sendToServer(new ActionPacket(ActionPacket.ARM, 0, sel.id()));
                        click();
                        return true;
                    }
                } else {
                    int w4 = font.width(Component.translatable("screen.dusklegion.use_gift")) + 12;
                    if (hit(mx, my, bx - w4, by - 4, w4, 15) && sel.restTicks() == 0) {
                        DLNetwork.sendToServer(new ActionPacket(ActionPacket.GIFT, 0, sel.id()));
                        click();
                        return true;
                    }
                }
            } else if (openType != null && !cards.isEmpty() && cards.get(0).back()) {
                // a stack's own orders: summon or dismiss all of this kind, or give them all one calling
                List<LegionPacket.Entry> members = cards.get(0).members();
                LegionPacket.Entry lead = members.get(0);
                int cx0 = left + 16 + (int) (font.width(Component.translatable("screen.dusklegion.calling_all").getString()) * 0.75F) + 4;
                if (hit(mx, my, cx0, by + 28, chipWidth(lead.calling()), 9)) {
                    DLNetwork.sendToServer(new ActionPacket(ActionPacket.CALLING_KIND, nextCalling(lead.calling(), 0), lead.id()));
                    click();
                    return true;
                }
                Component d = Component.translatable("screen.dusklegion.dismiss_these");
                int w1 = font.width(d) + 12;
                if (hit(mx, my, bx - w1, by - 4, w1, 15)) {
                    for (LegionPacket.Entry m : members) {
                        if (m.deployed()) {
                            DLNetwork.sendToServer(new ActionPacket(ActionPacket.DISMISS, 0, m.id()));
                        }
                    }
                    click();
                    return true;
                }
                Component sm = Component.translatable("screen.dusklegion.summon_these");
                int w2 = font.width(sm) + 12;
                if (hit(mx, my, bx - w1 - 4 - w2, by - 4, w2, 15)) {
                    for (LegionPacket.Entry m : members) {
                        if (!m.deployed() && m.restTicks() == 0) {
                            DLNetwork.sendToServer(new ActionPacket(ActionPacket.SUMMON, 0, m.id()));
                        }
                    }
                    click();
                    return true;
                }
            } else {
                Component d = Component.translatable("screen.dusklegion.dismiss_all");
                int w1 = font.width(d) + 12;
                if (hit(mx, my, bx - w1, by - 4, w1, 15)) {
                    DLNetwork.sendToServer(new ActionPacket(ActionPacket.DISMISS_ALL, 0, ActionPacket.NONE));
                    click();
                    return true;
                }
                Component sm = Component.translatable("screen.dusklegion.summon_all");
                int w2 = font.width(sm) + 12;
                if (hit(mx, my, bx - w1 - 4 - w2, by - 4, w2, 15)) {
                    DLNetwork.sendToServer(new ActionPacket(ActionPacket.SUMMON_ALL, 0, ActionPacket.NONE));
                    click();
                    return true;
                }
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    /** "Give it your gun" while you hold a TaCZ gun and it is out; "Take its gun" when it has one. */
    @javax.annotation.Nullable
    private Component armLabel(LegionPacket.Entry sel) {
        if (!sel.deployed() || sel.submerged() || minecraft == null || minecraft.player == null) {
            return null;
        }
        boolean holding = String.valueOf(net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(minecraft.player.getMainHandItem().getItem()))
                .equals("tacz:modern_kinetic_gun");
        net.minecraft.nbt.ListTag hands = sel.look().getList("HandItems", net.minecraft.nbt.Tag.TAG_COMPOUND);
        boolean armed = !hands.isEmpty() && hands.getCompound(0).getString("id").startsWith("tacz:");
        return holding ? Component.translatable("screen.dusklegion.arm") : armed ? Component.translatable("screen.dusklegion.disarm") : null;
    }

    // ------------------------------------------------------------------------------------------ callings

    /** The next calling in turn (a Herald only for a shadow of Wraith rank or better). */
    private static int nextCalling(int cur, int rank) {
        com.dusklegion.shadow.Calling[] all = com.dusklegion.shadow.Calling.values();
        for (int k = 1; k <= all.length; k++) {
            com.dusklegion.shadow.Calling c = all[Math.floorMod(cur + k, all.length)];
            if (c.minRank <= rank) {
                return c.ordinal();
            }
        }
        return Math.max(0, cur);
    }

    static void callingBadge(GuiGraphics g, int x, int y, int calling) {
        if (calling < 0) {
            return;
        }
        com.dusklegion.shadow.Calling c = com.dusklegion.shadow.Calling.byIndex(calling);
        net.minecraft.client.gui.Font f = net.minecraft.client.Minecraft.getInstance().font;
        g.fill(x, y, x + 8, y + 8, 0xD0120F13);
        g.fill(x, y + 7, x + 8, y + 8, c.color);
        g.drawString(f, String.valueOf(c.letter), x + 4 - f.width(String.valueOf(c.letter)) / 2, y, c.color, false);
    }

    private int chipWidth(int calling) {
        com.dusklegion.shadow.Calling c = com.dusklegion.shadow.Calling.byIndex(Math.max(0, calling));
        return (int) (font.width(Component.translatable("calling.dusklegion." + c.id).getString()) * 0.75F) + 14;
    }

    /** "[B] Bulwark" in its colour (a star when it is its own calling); returns the width. */
    private int callingChip(GuiGraphics g, int x, int y, int calling, boolean own, int mx, int my) {
        com.dusklegion.shadow.Calling c = com.dusklegion.shadow.Calling.byIndex(Math.max(0, calling));
        int w = chipWidth(calling);
        boolean hover = hit(mx, my, x, y - 1, w, 9);
        g.fill(x, y - 1, x + w, y + 8, hover ? 0xC0241B1A : 0x80120F13);
        g.fill(x, y + 7, x + w, y + 8, c.color);
        callingBadge(g, x, y - 1, calling);
        small(g, Component.translatable("calling.dusklegion." + c.id).getString() + (own ? "*" : ""), x + 10, y + 1, c.color, false);
        return w;
    }

    private static Component callingTip(int calling, boolean own, boolean click) {
        com.dusklegion.shadow.Calling c = com.dusklegion.shadow.Calling.byIndex(Math.max(0, calling));
        net.minecraft.network.chat.MutableComponent t = Component.empty()
                .append(Component.translatable("calling.dusklegion." + c.id).withStyle(s -> s.withColor(c.color & 0xFFFFFF)))
                .append(": ").append(Component.translatable("calling.dusklegion." + c.id + ".desc"));
        if (own) {
            t.append(" ").append(Component.translatable("screen.dusklegion.calling_own").withStyle(ChatFormatting.GREEN));
        }
        if (click) {
            t.append(" ").append(Component.translatable("screen.dusklegion.calling_click").withStyle(ChatFormatting.DARK_GRAY));
        }
        return t;
    }

    private void startRenaming(LegionPacket.Entry sel, int by) {
        stopRenaming(false);
        renaming = new net.minecraft.client.gui.components.EditBox(font, left + 15, by - 2, 110, 12, Component.empty());
        renaming.setMaxLength(20);
        renaming.setValue(sel.given());
        renamingId = sel.id();
        addRenderableWidget(renaming);
        setFocused(renaming);
        renaming.setFocused(true);
    }

    private void stopRenaming(boolean save) {
        if (renaming == null) {
            return;
        }
        if (save && renamingId != null && !renaming.getValue().isBlank()) {
            DLNetwork.sendToServer(new com.dusklegion.network.RenamePacket(renamingId, renaming.getValue().trim()));
        }
        removeWidget(renaming);
        renaming = null;
        renamingId = null;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        if (tab == 4) {
            guideScroll = Math.max(0, guideScroll - (int) Math.signum(delta) * 20);
            return true;
        }
        return super.mouseScrolled(mx, my, delta);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (renaming != null) {
            if (key == org.lwjgl.glfw.GLFW.GLFW_KEY_ENTER || key == org.lwjgl.glfw.GLFW.GLFW_KEY_KP_ENTER) {
                stopRenaming(true);
                return true;
            }
            if (key == org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE) {
                stopRenaming(false);
                return true;
            }
            return renaming.keyPressed(key, scan, mods) || renaming.canConsumeInput() || super.keyPressed(key, scan, mods);
        }
        if (BindClient.LEGION.matches(key, scan)) {
            onClose();
            return true;
        }
        if (key >= org.lwjgl.glfw.GLFW.GLFW_KEY_1 && key < org.lwjgl.glfw.GLFW.GLFW_KEY_1 + TABS.length) {
            tab = key - org.lwjgl.glfw.GLFW.GLFW_KEY_1;
            click();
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
