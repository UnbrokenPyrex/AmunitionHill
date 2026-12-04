package com.tacztycoon.client.screen;

import com.tacztycoon.economy.IncomeLog;
import com.tacztycoon.economy.Money;
import com.tacztycoon.economy.Ranks;
import com.tacztycoon.item.TycoonTabletItem;
import com.tacztycoon.network.TabletPacket;
import com.tacztycoon.network.TycoonNetwork;
import com.tacztycoon.tablet.TabletData;
import com.tacztycoon.tablet.TabletStates;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The Tycoon Tablet: Overview (money, rank, company, income graphs), Machines (every block the player owns and what it
 * is doing) and Orders. Asks the server for the open page every two seconds.
 */
public class TabletScreen extends Screen {
    private static final int W = 300;
    private static final int H = 190;
    private static final int BEZEL = 0xFF20242B;
    private static final int BEZEL_EDGE = 0xFF3A404A;
    private static final int CARD = 0xFF142230;
    private static final int CARD_EDGE = 0xFF1F3446;
    private static final int TEXT = 0xFFE6EDF3;
    private static final int DIM = 0xFF8798A8;
    private static final int GOLD = 0xFFE8B830;
    private static final int[] SOURCE_COLORS = {0xFF4FA3E0, 0xFF5BD46A, 0xFFE8B830, 0xFFE85A50, 0xFFB57BE8, 0xFF9AA5B0};
    private static final String[] TABS = {"overview", "machines", "orders"};
    private static final int ROW_M = 22;
    private static final int ROW_O = 26;

    private static final CompoundTag[] DATA = new CompoundTag[TABS.length];
    private static int lastTab;

    private int tab;
    private int left;
    private int top;
    private int filter;
    private int scroll;
    private int ticks;

    public static void open() {
        Minecraft.getInstance().setScreen(new TabletScreen());
    }

    public static void receive(CompoundTag data) {
        int t = data.getInt("Tab");
        if (t >= 0 && t < DATA.length) {
            DATA[t] = data;
        }
    }

    protected TabletScreen() {
        super(Component.translatable("item.tacztycoon.tycoon_tablet"));
        this.tab = lastTab;
    }

    @Override
    protected void init() {
        left = (width - W) / 2;
        top = (height - H) / 2;
        request();
    }

    @Override
    public void tick() {
        if (++ticks % 40 == 0) {
            request();
        }
    }

    private void request() {
        TycoonNetwork.sendToServer(new TabletPacket(tab));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    // ------------------------------------------------------------------ drawing helpers

    private void text(GuiGraphics g, Component c, float x, float y, int color, float scale) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(scale, scale, 1.0F);
        g.drawString(font, c, 0, 0, color, false);
        g.pose().popPose();
    }

    private void text(GuiGraphics g, String s, float x, float y, int color, float scale) {
        text(g, Component.literal(s), x, y, color, scale);
    }

    /** Draws text no wider than maxW (shrinking it, then cutting it). */
    private void fitText(GuiGraphics g, Component c, float x, float y, int color, float scale, int maxW) {
        float w = font.width(c) * scale;
        if (w > maxW) {
            float s2 = Math.max(scale * 0.75F, scale * maxW / w);
            if (font.width(c) * s2 > maxW) {
                String cut = font.plainSubstrByWidth(c.getString(), (int) (maxW / s2) - font.width("...")) + "...";
                text(g, Component.literal(cut).withStyle(c.getStyle()), x, y, color, s2);
                return;
            }
            text(g, c, x, y, color, s2);
            return;
        }
        text(g, c, x, y, color, scale);
    }

    private void rightText(GuiGraphics g, Component c, float right, float y, int color, float scale) {
        text(g, c, right - font.width(c) * scale, y, color, scale);
    }

    private static void card(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h, CARD_EDGE);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, CARD);
    }

    private static void bar(GuiGraphics g, int x, int y, int w, int h, float frac, int color) {
        g.fill(x, y, x + w, y + h, 0xFF0A1118);
        int f = Math.round(w * Mth.clamp(frac, 0.0F, 1.0F));
        if (f > 0) {
            g.fill(x, y, x + f, y + h, color);
        }
    }

    private static int energyColor(int permille) {
        return permille > 500 ? 0xFF5BD46A : permille > 150 ? 0xFFE8C040 : 0xFFE85A50;
    }

    private void icon(GuiGraphics g, ItemStack stack, float x, float y, float scale) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(scale, scale, 1.0F);
        g.renderItem(stack, 0, 0);
        g.pose().popPose();
    }

    // ------------------------------------------------------------------ frame

    @Override
    public void render(GuiGraphics g, int mx, int my, float partialTick) {
        renderBackground(g);
        // bezel with rounded corners, a camera dot and a home button
        g.fill(left + 3, top, left + W - 3, top + H, BEZEL);
        g.fill(left, top + 3, left + W, top + H - 3, BEZEL);
        g.fill(left + 1, top + 1, left + W - 1, top + 3, BEZEL);
        g.fill(left + 1, top + H - 3, left + W - 1, top + H - 1, BEZEL);
        g.fill(left + 3, top, left + W - 3, top + 1, BEZEL_EDGE);
        g.fill(left + W / 2 - 1, top + 3, left + W / 2 + 1, top + 5, 0xFF0C0E11);
        g.fillGradient(left + 8, top + 8, left + W - 8, top + H - 8, 0xFF10202E, 0xFF0A131C);
        drawTopBar(g, mx, my);
        CompoundTag d = DATA[tab];
        if (d == null) {
            Component c = Component.translatable("gui.tacztycoon.tablet.loading");
            text(g, c, left + W / 2F - font.width(c) / 2F, top + H / 2F, DIM, 1.0F);
        } else {
            switch (tab) {
                case TabletData.MACHINES -> drawMachines(g, d, mx, my);
                case TabletData.ORDERS -> drawOrders(g, d, mx, my);
                default -> drawOverview(g, d);
            }
        }
        super.render(g, mx, my, partialTick);
        tooltips(g, d, mx, my);
    }

    private int tabX(int i) {
        return left + 12 + i * 66;
    }

    private boolean overBell(double mx, double my) {
        return mx >= left + W - 24 && mx < left + W - 12 && my >= top + 10 && my < top + 22;
    }

    private void drawTopBar(GuiGraphics g, int mx, int my) {
        for (int i = 0; i < TABS.length; i++) {
            int x = tabX(i);
            boolean sel = i == tab;
            boolean hover = mx >= x && mx < x + 62 && my >= top + 10 && my < top + 23;
            g.fill(x, top + 10, x + 62, top + 23, sel ? 0xFF234A6E : hover ? 0xFF1A3348 : 0xFF14283A);
            if (sel) {
                g.fill(x, top + 22, x + 62, top + 23, GOLD);
            }
            Component c = Component.translatable("gui.tacztycoon.tablet.tab." + TABS[i]);
            text(g, c, x + 31 - font.width(c) * 0.8F / 2F, top + 13, sel ? TEXT : DIM, 0.8F);
        }
        CompoundTag d = DATA[tab];
        if (d != null) {
            long dayTime = d.getLong("DayTime");
            int hour = (int) ((dayTime / 1000L + 6) % 24);
            int minute = (int) ((dayTime % 1000L) * 60L / 1000L);
            Component clock = Component.translatable("gui.tacztycoon.tablet.clock", d.getLong("Day"), String.format(Locale.ROOT, "%02d:%02d", hour, minute));
            rightText(g, clock, left + W - 28, top + 13, DIM, 0.75F);
        }
        ItemStack tablet = minecraft == null || minecraft.player == null ? ItemStack.EMPTY : TycoonTabletItem.find(minecraft.player);
        boolean on = tablet.isEmpty() || TycoonTabletItem.alertsOn(tablet);
        g.fill(left + W - 24, top + 10, left + W - 12, top + 22, overBell(mx, my) ? 0xFF1A3348 : 0xFF14283A);
        icon(g, new ItemStack(Items.BELL), left + W - 23, top + 11, 0.625F);
        if (!on) {
            g.fill(left + W - 23, top + 21, left + W - 13, top + 19, 0xFFE85A50);
            for (int i = 0; i < 10; i++) {
                g.fill(left + W - 23 + i, top + 20 - i, left + W - 22 + i, top + 21 - i, 0xFFE85A50);
            }
        }
    }

    // ------------------------------------------------------------------ overview

    private void drawOverview(GuiGraphics g, CompoundTag d) {
        int cx = left + 12;
        int cy = top + 28;
        // money card
        card(g, cx, cy, 128, 62);
        text(g, Component.translatable("gui.tacztycoon.tablet.balance"), cx + 6, cy + 5, DIM, 0.65F);
        fitText(g, Component.literal(Money.format(d.getLong("Balance"))), cx + 6, cy + 12, GOLD, 1.3F, 116);
        int rank = d.getInt("Rank");
        MutableComponent rankName = Ranks.name(rank).copy();
        if (d.getInt("Prestige") > 0) {
            rankName.append(Component.literal(" ★" + (d.getInt("Prestige") > 1 ? d.getInt("Prestige") : "")).withStyle(ChatFormatting.GOLD));
        }
        fitText(g, rankName, cx + 6, cy + 27, TEXT, 0.85F, 116);
        long floor = d.getLong("RankFloor");
        long next = d.getLong("NextRank");
        long life = d.getLong("Lifetime");
        float frac = next <= 0 ? 1.0F : (float) (life - floor) / Math.max(1L, next - floor);
        bar(g, cx + 6, cy + 38, 116, 4, frac, GOLD);
        Component toNext = next <= 0 ? Component.translatable("gui.tacztycoon.tablet.top_rank")
                : Component.translatable("gui.tacztycoon.tablet.to_next", Money.compact(Math.max(0L, next - life)), Ranks.name(rank + 1));
        fitText(g, toNext, cx + 6, cy + 45, DIM, 0.65F, 116);
        fitText(g, Component.translatable("gui.tacztycoon.tablet.sales", String.format(Locale.ROOT, "%.2f", d.getDouble("SaleMultiplier"))),
                cx + 6, cy + 53, 0xFF9FD4FF, 0.65F, 116);
        // company
        card(g, cx, cy + 66, 128, 22);
        text(g, Component.translatable("gui.tacztycoon.tablet.company"), cx + 6, cy + 70, DIM, 0.6F);
        if (d.contains("Company")) {
            fitText(g, Component.literal(d.getString("Company")), cx + 6, cy + 77, TEXT, 0.8F, 64);
            rightText(g, Component.literal(Money.compact(d.getLong("CompanyBalance"))), cx + 122, cy + 77, 0xFF8FC2FF, 0.8F);
        } else {
            fitText(g, Component.translatable("gui.tacztycoon.tablet.no_company"), cx + 6, cy + 77, DIM, 0.7F, 116);
        }
        // machines
        card(g, cx, cy + 92, 128, 22);
        text(g, Component.translatable("gui.tacztycoon.tablet.machines_card"), cx + 6, cy + 96, DIM, 0.6F);
        int total = d.getInt("Machines");
        int busy = d.getInt("Busy");
        int problems = d.getInt("Problems");
        MutableComponent sum = Component.translatable("gui.tacztycoon.tablet.machines_sum", total, busy);
        if (problems > 0) {
            sum.append(Component.translatable("gui.tacztycoon.tablet.machines_problems", problems).withStyle(st -> st.withColor(0xE85A50)));
        }
        fitText(g, sum, cx + 6, cy + 103, TEXT, 0.75F, 116);
        // last 7 days
        int rx = cx + 134;
        card(g, rx, cy, 142, 62);
        text(g, Component.translatable("gui.tacztycoon.tablet.week"), rx + 6, cy + 5, DIM, 0.65F);
        long[] week = d.getLongArray("Week");
        long wmax = 1;
        for (long v : week) {
            wmax = Math.max(wmax, v);
        }
        rightText(g, Component.literal(Money.compact(wmax)), rx + 136, cy + 5, DIM, 0.6F);
        for (int i = 0; i < week.length; i++) {
            int bx = rx + 8 + i * 19;
            int bh = (int) (36 * week[i] / wmax);
            g.fill(bx, cy + 50 - 36, bx + 13, cy + 50, 0xFF0E1A25);
            if (bh > 0) {
                g.fillGradient(bx, cy + 50 - bh, bx + 13, cy + 50, i == week.length - 1 ? GOLD : 0xFF4FA3E0, i == week.length - 1 ? 0xFFA07A10 : 0xFF2A6A9A);
            }
            Component lbl = i == week.length - 1 ? Component.translatable("gui.tacztycoon.tablet.today")
                    : Component.literal(String.valueOf(d.getLong("Day") - (week.length - 1 - i)));
            text(g, lbl, bx + 6.5F - font.width(lbl) * 0.5F / 2F, cy + 53, DIM, 0.5F);
        }
        // last 24 hours
        card(g, rx, cy + 66, 142, 48);
        text(g, Component.translatable("gui.tacztycoon.tablet.hours"), rx + 6, cy + 70, DIM, 0.6F);
        long[] hours = d.getLongArray("Hours");
        long hmax = 1;
        for (long v : hours) {
            hmax = Math.max(hmax, v);
        }
        rightText(g, Component.literal(Money.compact(hmax)), rx + 136, cy + 70, DIM, 0.55F);
        for (int i = 0; i < hours.length; i++) {
            int bx = rx + 7 + i * 5 + i / 4;
            int bh = (int) (30 * hours[i] / hmax);
            g.fill(bx, cy + 109 - 30, bx + 4, cy + 109, 0xFF0E1A25);
            if (bh > 0) {
                g.fill(bx, cy + 109 - bh, bx + 4, cy + 109, i == hours.length - 1 ? GOLD : 0xFF5BD46A);
            }
        }
        // today by source
        card(g, cx, cy + 118, 276, 32);
        long[] today = d.getLongArray("Today");
        long sum2 = 0;
        for (long v : today) {
            sum2 += v;
        }
        text(g, Component.translatable("gui.tacztycoon.tablet.today_total", Money.format(sum2)), cx + 6, cy + 122, TEXT, 0.7F);
        int bx = cx + 6;
        g.fill(bx, cy + 130, bx + 264, cy + 136, 0xFF0E1A25);
        if (sum2 > 0) {
            int x = bx;
            for (int i = 0; i < today.length; i++) {
                int w = (int) Math.round(264.0D * today[i] / sum2);
                if (i == today.length - 1) {
                    w = bx + 264 - x;
                }
                if (w > 0 && today[i] > 0) {
                    g.fill(x, cy + 130, x + w, cy + 136, SOURCE_COLORS[i]);
                    x += w;
                }
            }
        }
        for (int i = 0; i < IncomeLog.Source.values().length && i < today.length; i++) {
            int lx = cx + 6 + i * 44;
            g.fill(lx, cy + 140, lx + 4, cy + 144, SOURCE_COLORS[i]);
            fitText(g, Component.translatable("gui.tacztycoon.tablet.source." + i).append(" " + Money.compact(today[i])), lx + 6, cy + 140,
                    today[i] > 0 ? TEXT : DIM, 0.55F, 37);
        }
    }

    // ------------------------------------------------------------------ machines

    private record Row(ResourceKeyName dim, BlockPos pos, ItemStack icon, Component name, int state, int energy, int progress,
                       Component detail, boolean turret, ItemStack extra) {
    }

    private record ResourceKeyName(String id) {
    }

    private List<Row> rows(CompoundTag d) {
        List<Row> all = new ArrayList<>();
        ListTag list = d.getList("List", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag t = list.getCompound(i);
            Component name = Component.Serializer.fromJson(t.getString("Name"));
            Component detail = Component.Serializer.fromJson(t.getString("Detail"));
            all.add(new Row(new ResourceKeyName(t.getString("Dim")), BlockPos.of(t.getLong("Pos")), ItemStack.of(t.getCompound("Icon")),
                    name == null ? Component.empty() : name, t.getInt("State"), t.getInt("Energy"), t.getInt("Progress"),
                    detail == null ? Component.empty() : detail, t.getBoolean("Turret"),
                    t.contains("Extra") ? ItemStack.of(t.getCompound("Extra")) : ItemStack.EMPTY));
        }
        return all;
    }

    private List<Row> filtered(List<Row> all) {
        List<Row> out = new ArrayList<>();
        for (Row r : all) {
            if (filter == 0 || (filter == 1 && TabletStates.problem(r.state)) || (filter == 2 && r.turret)) {
                out.add(r);
            }
        }
        return out;
    }

    private int[] chipX() {
        return new int[]{left + 12, left + 62, left + 128};
    }

    private void drawMachines(GuiGraphics g, CompoundTag d, int mx, int my) {
        int cx = left + 12;
        int cy = top + 28;
        List<Row> all = rows(d);
        int problems = 0;
        int turrets = 0;
        int busy = 0;
        for (Row r : all) {
            if (TabletStates.problem(r.state)) {
                problems++;
            }
            if (r.turret) {
                turrets++;
            }
            if (TabletStates.busy(r.state)) {
                busy++;
            }
        }
        int[] counts = {all.size(), problems, turrets};
        String[] keys = {"all", "problems", "turrets"};
        int[] xs = chipX();
        for (int i = 0; i < 3; i++) {
            int w = i == 0 ? 46 : 62;
            boolean sel = filter == i;
            boolean hover = mx >= xs[i] && mx < xs[i] + w && my >= cy && my < cy + 12;
            g.fill(xs[i], cy, xs[i] + w, cy + 12, sel ? 0xFF234A6E : hover ? 0xFF1A3348 : 0xFF14283A);
            Component c = Component.translatable("gui.tacztycoon.tablet.filter." + keys[i], counts[i]);
            int color = i == 1 && problems > 0 ? 0xFFE85A50 : sel ? TEXT : DIM;
            text(g, c, xs[i] + w / 2F - font.width(c) * 0.7F / 2F, cy + 3, color, 0.7F);
        }
        rightText(g, Component.translatable("gui.tacztycoon.tablet.busy_count", busy), cx + 276, cy + 3, 0xFF5BD46A, 0.7F);
        List<Row> rows = filtered(all);
        int listTop = cy + 16;
        int visible = 6;
        scroll = Mth.clamp(scroll, 0, Math.max(0, rows.size() - visible));
        if (rows.isEmpty()) {
            Component a = Component.translatable(all.isEmpty() ? "gui.tacztycoon.tablet.empty_machines" : "gui.tacztycoon.tablet.empty_filter");
            text(g, a, left + W / 2F - font.width(a) * 0.8F / 2F, listTop + 40, DIM, 0.8F);
            if (all.isEmpty()) {
                Component b = Component.translatable("gui.tacztycoon.tablet.empty_machines2");
                GuiDraw.wrap(g, font, b, left + 40, listTop + 54, W - 80, DIM, 0.7F, 3);
            }
            return;
        }
        var player = minecraft == null ? null : minecraft.player;
        for (int i = 0; i < visible && scroll + i < rows.size(); i++) {
            Row r = rows.get(scroll + i);
            int y = listTop + i * ROW_M;
            int x = cx;
            int right = cx + 270;
            boolean hover = mx >= x && mx < right && my >= y && my < y + ROW_M - 1;
            g.fill(x, y, right, y + ROW_M - 1, hover ? 0xFF1B2D3D : (i % 2 == 0 ? 0xFF132230 : 0xFF111E2A));
            g.fill(x, y, x + 2, y + ROW_M - 1, TabletStates.color(r.state));
            icon(g, r.icon, x + 5, y + 3, 1.0F);
            fitText(g, r.name, x + 24, y + 3, TEXT, 0.8F, 118);
            MutableComponent line = Component.translatable("gui.tacztycoon.tablet.state." + r.state).copy();
            if (!r.detail.getString().isEmpty()) {
                line.append(Component.literal(" · ").withStyle(ChatFormatting.DARK_GRAY)).append(r.detail.copy().withStyle(ChatFormatting.GRAY));
            }
            if (!r.extra.isEmpty()) {
                line.append(" ").append(r.extra.getHoverName().copy().withStyle(ChatFormatting.GRAY));
            }
            fitText(g, line, x + 24, y + 12, TabletStates.color(r.state), 0.65F, 140);
            // energy and progress
            int bx = right - 118;
            if (r.energy >= 0) {
                text(g, "⚡", bx - 6, y + 3, 0xFFE8C040, 0.6F);
                bar(g, bx, y + 4, 44, 3, r.energy / 1000F, energyColor(r.energy));
            }
            if (r.progress >= 0) {
                bar(g, bx, y + 12, 44, 3, r.progress / 1000F, 0xFF4FA3E0);
            }
            // where it is
            rightText(g, Component.translatable("gui.tacztycoon.tablet.coords", r.pos.getX(), r.pos.getY(), r.pos.getZ()), right - 3, y + 3, DIM, 0.6F);
            Component where;
            if (player != null && player.level().dimension().location().toString().equals(r.dim.id)) {
                double dx = r.pos.getX() + 0.5 - player.getX();
                double dz = r.pos.getZ() + 0.5 - player.getZ();
                int dist = (int) Math.sqrt(dx * dx + dz * dz);
                String[] dirs = {"N", "NE", "E", "SE", "S", "SW", "W", "NW"};
                double ang = Math.toDegrees(Math.atan2(dx, -dz));
                String dir = dirs[(int) Math.round(((ang % 360) + 360) % 360 / 45.0) % 8];
                where = dist < 2 ? Component.translatable("gui.tacztycoon.tablet.here") : Component.literal(dist + "m " + dir);
            } else {
                String id = r.dim.id;
                where = Component.literal(id.substring(id.indexOf(':') + 1).replace('_', ' '));
            }
            rightText(g, where, right - 3, y + 12, 0xFFB8C4D0, 0.6F);
        }
        if (rows.size() > visible) {
            int trackH = visible * ROW_M - 1;
            int knob = Math.max(10, trackH * visible / rows.size());
            int ky = listTop + (trackH - knob) * scroll / Math.max(1, rows.size() - visible);
            g.fill(cx + 272, listTop, cx + 275, listTop + trackH, 0xFF0A1118);
            g.fill(cx + 272, ky, cx + 275, ky + knob, 0xFF3A5A78);
        }
    }

    @Nullable
    private Row rowAt(CompoundTag d, double mx, double my) {
        if (tab != TabletData.MACHINES || d == null) {
            return null;
        }
        List<Row> rows = filtered(rows(d));
        int listTop = top + 28 + 16;
        if (mx < left + 12 || mx >= left + 12 + 270 || my < listTop) {
            return null;
        }
        int i = (int) ((my - listTop) / ROW_M);
        if (i < 0 || i >= 6 || scroll + i >= rows.size()) {
            return null;
        }
        return rows.get(scroll + i);
    }

    // ------------------------------------------------------------------ orders

    private void drawOrders(GuiGraphics g, CompoundTag d, int mx, int my) {
        int cx = left + 12;
        int cy = top + 28;
        ListTag list = d.getList("List", Tag.TAG_COMPOUND);
        if (list.isEmpty()) {
            Component a = Component.translatable("gui.tacztycoon.tablet.no_orders");
            text(g, a, left + W / 2F - font.width(a) * 0.8F / 2F, cy + 50, DIM, 0.8F);
        }
        for (int i = 0; i < list.size() && i < 5; i++) {
            CompoundTag t = list.getCompound(i);
            int y = cy + i * ROW_O;
            int right = cx + 276;
            g.fill(cx, y, right, y + ROW_O - 2, i % 2 == 0 ? 0xFF132230 : 0xFF111E2A);
            ItemStack stack = ItemStack.of(t.getCompound("Icon"));
            icon(g, stack, cx + 5, y + 4, 1.0F);
            int amount = t.getInt("Amount");
            int delivered = t.getInt("Delivered");
            fitText(g, Component.translatable("gui.tacztycoon.tablet.order_line", amount, stack.getHoverName()), cx + 25, y + 4, TEXT, 0.8F, 150);
            Component client = Component.Serializer.fromJson(t.getString("Client"));
            fitText(g, Component.translatable("gui.tacztycoon.tablet.order_for", client == null ? "" : client, Money.format(t.getLong("Reward"))),
                    cx + 25, y + 14, DIM, 0.65F, 150);
            bar(g, right - 96, y + 6, 64, 5, (float) delivered / Math.max(1, amount), GOLD);
            rightText(g, Component.literal(delivered + "/" + amount), right - 6, y + 5, TEXT, 0.7F);
            long left2 = t.getLong("DaysLeft");
            Component due = left2 <= 0 ? Component.translatable("gui.tacztycoon.tablet.due_today")
                    : Component.translatable("gui.tacztycoon.tablet.due", left2);
            text(g, due, right - 96, y + 14, left2 <= 0 ? 0xFFE85A50 : left2 == 1 ? 0xFFE8A040 : DIM, 0.65F);
        }
        Component footer = Component.translatable("gui.tacztycoon.tablet.orders_footer", d.getInt("Done"), d.getInt("Slots"));
        fitText(g, footer, cx + 2, top + H - 20, DIM, 0.65F, 272);
    }

    // ------------------------------------------------------------------ tooltips and input

    private void tooltips(GuiGraphics g, @Nullable CompoundTag d, int mx, int my) {
        if (overBell(mx, my)) {
            ItemStack tablet = minecraft == null || minecraft.player == null ? ItemStack.EMPTY : TycoonTabletItem.find(minecraft.player);
            boolean on = tablet.isEmpty() || TycoonTabletItem.alertsOn(tablet);
            g.renderTooltip(font, font.split(Component.translatable(on ? "gui.tacztycoon.tablet.alerts_on" : "gui.tacztycoon.tablet.alerts_off"), 180),
                    mx, my);
            return;
        }
        Row r = rowAt(d, mx, my);
        if (r != null) {
            List<Component> lines = new ArrayList<>();
            lines.add(r.name.copy().withStyle(ChatFormatting.WHITE));
            lines.add(Component.translatable("gui.tacztycoon.tablet.state." + r.state).withStyle(st -> st.withColor(TabletStates.color(r.state) & 0xFFFFFF)));
            if (!r.detail.getString().isEmpty()) {
                MutableComponent det = r.detail.copy();
                if (!r.extra.isEmpty()) {
                    det.append(" ").append(r.extra.getHoverName());
                }
                lines.add(det.withStyle(ChatFormatting.GRAY));
            }
            if (r.energy >= 0) {
                lines.add(Component.translatable("gui.tacztycoon.tablet.energy_tip", r.energy / 10).withStyle(ChatFormatting.YELLOW));
            }
            if (r.progress >= 0) {
                lines.add(Component.translatable("gui.tacztycoon.tablet.progress_tip", r.progress / 10).withStyle(ChatFormatting.AQUA));
            }
            lines.add(Component.translatable("gui.tacztycoon.tablet.coords", r.pos.getX(), r.pos.getY(), r.pos.getZ())
                    .append(" (" + r.dim.id + ")").withStyle(ChatFormatting.DARK_GRAY));
            g.renderComponentTooltip(font, lines, mx, my);
        }
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        for (int i = 0; i < TABS.length; i++) {
            int x = tabX(i);
            if (mx >= x && mx < x + 62 && my >= top + 10 && my < top + 23) {
                if (tab != i) {
                    tab = i;
                    lastTab = i;
                    scroll = 0;
                    request();
                    click();
                }
                return true;
            }
        }
        if (overBell(mx, my)) {
            TycoonNetwork.sendToServer(new TabletPacket(TabletPacket.TOGGLE_ALERTS));
            click();
            return true;
        }
        if (tab == TabletData.MACHINES) {
            int[] xs = chipX();
            for (int i = 0; i < 3; i++) {
                int w = i == 0 ? 46 : 62;
                if (mx >= xs[i] && mx < xs[i] + w && my >= top + 28 && my < top + 40) {
                    filter = i;
                    scroll = 0;
                    click();
                    return true;
                }
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        if (tab == TabletData.MACHINES) {
            scroll -= (int) Math.signum(delta);
            if (scroll < 0) {
                scroll = 0;
            }
            return true;
        }
        return super.mouseScrolled(mx, my, delta);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (minecraft != null && minecraft.options.keyInventory.matches(key, scan)) {
            onClose();
            return true;
        }
        if (key == org.lwjgl.glfw.GLFW.GLFW_KEY_TAB) {
            tab = (tab + 1) % TABS.length;
            lastTab = tab;
            scroll = 0;
            request();
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    private void click() {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
    }
}
