package com.tacztycoon.client.quest;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.tacztycoon.quest.QuestDefs;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.advancements.Advancement;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SpawnEggItem;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;

/**
 * The quest book as a military field tablet: chapters down the left with their progress, each chapter a map of quests
 * that pans (drag) and zooms (wheel), lines between quests that light up as they unlock, and a detail panel that slides
 * in with the objectives, the rewards and the buttons. Everything eases in and out; quests that are ready pulse, rewards
 * waiting glow amber, finished quests burst when they complete with the book open.
 */
public class QuestBookScreen extends Screen {
    static final int BG = 0xFA070F0B;
    static final int PANEL = 0xF00B1611;
    static final int PANEL2 = 0xF5101E17;
    static final int LINE = 0xFF244A35;
    static final int ACCENT = 0xFF5CFF8A;
    static final int ACCENT_DIM = 0xFF2E7A46;
    static final int AMBER = 0xFFFFC040;
    static final int TEXT = 0xFFD6F5DE;
    static final int DIM = 0xFF7FA38C;
    static final int LOCKED = 0xFF34443B;
    static final int CYAN = 0xFF60E0FF;
    private static final float UNIT = 46.0F;
    private static final int NODE = 26;
    private static final int TOP = 32;

    private static String lastChapter;
    private static final Map<String, float[]> CAMERA = new HashMap<>();

    private final long openedAt = Util.getMillis();
    private long lastFrame = openedAt;
    private QuestDefs.Chapter chapter;
    private long chapterAt;
    private float panX;
    private float panY;
    private float zoom = 1.0F;
    private float tPanX;
    private float tPanY;
    private float tZoom = 1.0F;
    private QuestDefs.Quest selected;
    private QuestDefs.Quest shown;
    private float panel;
    private QuestDefs.Quest hovered;
    private EditBox search;
    private float sideScroll;
    private float detailScroll;
    private boolean pressedOnMap;
    private boolean dragging;
    private double pressX;
    private double pressY;
    private final List<float[]> particles = new ArrayList<>();
    private final Map<String, Float> anim = new HashMap<>();
    private final Random random = new Random();
    private final List<Hit> hits = new ArrayList<>();

    private record Hit(int x0, int y0, int x1, int y1, Runnable action) {
        boolean in(double x, double y) {
            return x >= x0 && x < x1 && y >= y0 && y < y1;
        }
    }

    public QuestBookScreen() {
        super(Component.translatable("quest.tacztycoon.title"));
    }

    public static void open() {
        Minecraft.getInstance().setScreen(new QuestBookScreen());
        QuestClient.click();
    }

    // ------------------------------------------------------------------------------------------------ layout helpers
    /** The chapter list: narrower on small screens (big GUI scales). */
    private int side() {
        return Mth.clamp(width / 4, 96, 138);
    }

    private boolean compact() {
        return width < 520;
    }

    private int mapX0() {
        return side();
    }

    private int mapY0() {
        return TOP;
    }

    private int mapX1() {
        return width;
    }

    private int mapY1() {
        return height;
    }

    private int panelWidth() {
        return Mth.clamp((width - side()) * 11 / 20, 150, 230);
    }

    private float sx(float wx) {
        return (mapX0() + mapX1()) / 2.0F + (wx - panX) * zoom;
    }

    private float sy(float wy) {
        return (mapY0() + mapY1()) / 2.0F + (wy - panY) * zoom;
    }

    private static float easeOut(float t) {
        t = Mth.clamp(t, 0, 1);
        return 1 - (1 - t) * (1 - t) * (1 - t);
    }

    private static float easeBack(float t) {
        t = Mth.clamp(t, 0, 1);
        float c = 1.70158F;
        return 1 + (c + 1) * (float) Math.pow(t - 1, 3) + c * (float) Math.pow(t - 1, 2);
    }

    private static int alpha(int color, float a) {
        int al = (int) (((color >>> 24) & 0xFF) * Mth.clamp(a, 0, 1));
        return (al << 24) | (color & 0xFFFFFF);
    }

    private float approach(String key, float target, float speed, float dt) {
        float v = anim.getOrDefault(key, target == 0 ? 0.0F : 0.0F);
        v += (target - v) * Math.min(1.0F, dt * speed);
        anim.put(key, v);
        return v;
    }

    // ------------------------------------------------------------------------------------------------ setup
    @Override
    protected void init() {
        search = new EditBox(font, width - 150, 12, 112, 12, Component.translatable("quest.tacztycoon.search"));
        search.setBordered(false);
        search.setMaxLength(40);
        search.setTextColor(TEXT);
        search.setHint(Component.translatable("quest.tacztycoon.search").withStyle(ChatFormatting.DARK_GREEN));
        addRenderableWidget(search);
        QuestDefs defs = QuestClient.defs();
        if (chapter == null && !defs.chapters.isEmpty()) {
            QuestDefs.Chapter start = defs.chapters.get(0);
            for (QuestDefs.Chapter c : defs.chapters) {
                if (c.id().equals(lastChapter)) {
                    start = c;
                }
            }
            selectChapter(start, true);
        }
    }

    private void selectChapter(QuestDefs.Chapter c, boolean instant) {
        if (c == null) {
            return;
        }
        chapter = c;
        lastChapter = c.id();
        chapterAt = Util.getMillis();
        selected = null;
        float[] cam = CAMERA.get(c.id());
        if (cam == null) {
            cam = fit(c);
        }
        tPanX = cam[0];
        tPanY = cam[1];
        tZoom = cam[2];
        if (instant) {
            panX = tPanX;
            panY = tPanY;
            zoom = tZoom;
        }
    }

    /** A camera that shows the whole chapter. */
    private float[] fit(QuestDefs.Chapter c) {
        if (c.quests().isEmpty()) {
            return new float[]{0, 0, 1};
        }
        float minX = Float.MAX_VALUE, minY = Float.MAX_VALUE, maxX = -Float.MAX_VALUE, maxY = -Float.MAX_VALUE;
        for (QuestDefs.Quest q : c.quests()) {
            minX = Math.min(minX, q.x());
            maxX = Math.max(maxX, q.x());
            minY = Math.min(minY, q.y());
            maxY = Math.max(maxY, q.y());
        }
        float w = (maxX - minX + 2) * UNIT;
        float h = (maxY - minY + 2) * UNIT;
        float z = Mth.clamp(Math.min((width - side()) / w, (height - TOP) / h), 0.6F, 1.35F);
        return new float[]{(minX + maxX) / 2 * UNIT, (minY + maxY) / 2 * UNIT, z};
    }

    private void focus(QuestDefs.Quest q) {
        if (q == null) {
            return;
        }
        if (chapter == null || !chapter.id().equals(q.chapter())) {
            for (QuestDefs.Chapter c : QuestClient.defs().chapters) {
                if (c.id().equals(q.chapter())) {
                    selectChapter(c, false);
                }
            }
        }
        // leave room for the detail panel on the right
        tPanX = q.x() * UNIT + panelWidth() / 2.0F / Math.max(0.6F, tZoom);
        tPanY = q.y() * UNIT;
        tZoom = Math.max(tZoom, 1.0F);
        select(q);
    }

    private void select(QuestDefs.Quest q) {
        selected = q;
        detailScroll = 0;
        if (q != null) {
            shown = q;
        }
        QuestClient.click();
    }

    /** The quest to do next: rewards waiting first, then started ones, then ones that are open; this chapter first. */
    private QuestDefs.Quest nextObjective() {
        List<QuestDefs.Chapter> order = new ArrayList<>(QuestClient.defs().chapters);
        if (chapter != null) {
            order.remove(chapter);
            order.add(0, chapter);
        }
        for (QuestClient.State want : new QuestClient.State[]{QuestClient.State.CLAIMABLE, QuestClient.State.IN_PROGRESS,
                QuestClient.State.AVAILABLE}) {
            for (QuestDefs.Chapter c : order) {
                for (QuestDefs.Quest q : c.quests()) {
                    if (QuestClient.state(q) == want) {
                        return q;
                    }
                }
            }
        }
        return null;
    }

    private boolean matches(QuestDefs.Quest q) {
        String s = search == null ? "" : search.getValue().trim().toLowerCase(Locale.ROOT);
        return !s.isEmpty() && (q.title().toLowerCase(Locale.ROOT).contains(s) || q.subtitle().toLowerCase(Locale.ROOT).contains(s));
    }

    // ------------------------------------------------------------------------------------------------ drawing
    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        long now = Util.getMillis();
        float dt = Math.min(0.1F, (now - lastFrame) / 1000.0F);
        lastFrame = now;
        float t = (now - openedAt) / 1000.0F;
        hits.clear();
        deferred = null;
        // camera easing
        float k = Math.min(1.0F, dt * 9.0F);
        panX += (tPanX - panX) * k;
        panY += (tPanY - panY) * k;
        zoom += (tZoom - zoom) * k;
        if (chapter != null) {
            CAMERA.put(chapter.id(), new float[]{tPanX, tPanY, tZoom});
        }
        panel += ((selected != null ? 1.0F : 0.0F) - panel) * Math.min(1.0F, dt * 12.0F);
        if (selected == null && panel < 0.01F) {
            shown = null;
        }
        float boot = easeOut(t / 0.35F);
        g.fill(0, 0, width, height, alpha(BG, boot));
        QuestDefs defs = QuestClient.defs();
        if (defs.chapters.isEmpty()) {
            g.drawCenteredString(font, Component.translatable("quest.tacztycoon.empty"), width / 2, height / 2, DIM);
            super.render(g, mouseX, mouseY, partialTick);
            return;
        }
        drawMap(g, mouseX, mouseY, t, dt);
        drawSidebar(g, mouseX, mouseY, t, dt);
        drawTopBar(g, mouseX, mouseY, t);
        if (panel > 0.01F && shown != null) {
            drawDetail(g, mouseX, mouseY, t, dt);
        }
        drawParticles(g, dt);
        // boot sweep: a bright line runs down the screen as the tablet wakes
        if (t < 0.6F) {
            int y = (int) (easeOut(t / 0.6F) * height);
            g.fill(0, y - 1, width, y + 1, alpha(ACCENT, 1 - t / 0.6F));
            g.fill(0, y, width, height, alpha(0xFF000000, 0.6F * (1 - t / 0.6F)));
        }
        super.render(g, mouseX, mouseY, partialTick);
        g.pose().pushPose();
        g.pose().translate(0, 0, 500);
        if (deferred != null) {
            deferred.run(); // item tooltips from the detail panel, over everything
        } else if (hovered != null && !dragging) {
            List<Component> tip = new ArrayList<>();
            tip.add(Component.literal(hovered.title()).withStyle(ChatFormatting.GREEN));
            if (!hovered.subtitle().isEmpty()) {
                tip.add(Component.literal(hovered.subtitle()).withStyle(ChatFormatting.GRAY));
            }
            tip.add(stateText(QuestClient.state(hovered)));
            g.renderComponentTooltip(font, tip, mouseX, mouseY);
        }
        g.pose().popPose();
    }

    private Component stateText(QuestClient.State s) {
        return switch (s) {
            case LOCKED -> Component.translatable("quest.tacztycoon.state.locked").withStyle(ChatFormatting.DARK_GRAY);
            case AVAILABLE -> Component.translatable("quest.tacztycoon.state.available").withStyle(ChatFormatting.GREEN);
            case IN_PROGRESS -> Component.translatable("quest.tacztycoon.state.progress").withStyle(ChatFormatting.AQUA);
            case CLAIMABLE -> Component.translatable("quest.tacztycoon.state.claimable").withStyle(ChatFormatting.GOLD);
            case DONE -> Component.translatable("quest.tacztycoon.state.done").withStyle(ChatFormatting.DARK_GREEN);
        };
    }

    private void drawTopBar(GuiGraphics g, int mx, int my, float t) {
        g.fill(0, 0, width, TOP, PANEL);
        g.fill(0, TOP - 1, width, TOP, ACCENT_DIM);
        String title = Component.translatable(compact() ? "quest.tacztycoon.title_short" : "quest.tacztycoon.title").getString();
        int shownChars = Math.min(title.length(), (int) (t * 40));
        String typed = title.substring(0, shownChars) + ((t * 2 % 2) < 1 ? "_" : " ");
        g.drawString(font, typed, 10, 7, ACCENT, false);
        QuestDefs defs = QuestClient.defs();
        int done = QuestClient.doneCount(null);
        int total = defs.quests.size();
        String count = done + " / " + total;
        g.drawString(font, count, 10, 19, DIM, false);
        int bx = 14 + font.width(count);
        bar(g, bx, 21, 80, 3, total == 0 ? 0 : done / (float) total, "overall", ACCENT);
        // the search box at the right, then the buttons to its left (short labels on small screens)
        int left = Math.max(font.width(title) + 22, bx + 86);
        int claim = QuestClient.claimableCount(null);
        Component n = Component.translatable(compact() ? "quest.tacztycoon.next_short" : "quest.tacztycoon.next");
        Component c = Component.translatable(compact() ? "quest.tacztycoon.claim_all_short" : "quest.tacztycoon.claim_all", claim);
        int nw = font.width(n) + 12;
        int cw = claim > 0 ? font.width(c) + 12 : 0;
        int sw = Mth.clamp(width - 10 - left - nw - cw - 18, 50, 144);
        int sx0 = width - 10 - sw;
        int x = sx0 - 6;
        if (claim > 0) {
            x -= cw;
            float pulse = 0.6F + 0.4F * Mth.sin(t * 5);
            button(g, x, 8, cw, 16, c, AMBER, pulse, mx, my, QuestClient::claimAll);
            x -= 6;
        }
        x -= nw;
        button(g, x, 8, nw, 16, n, ACCENT, 1.0F, mx, my, () -> focus(nextObjective()));
        if (search != null) {
            search.setX(sx0 + 4);
            search.setWidth(sw - 8);
        }
        g.fill(sx0, 7, width - 10, 25, 0xFF07100B);
        frame(g, sx0, 7, width - 10, 25, search != null && search.isFocused() ? ACCENT : ACCENT_DIM);
    }

    private void button(GuiGraphics g, int x, int y, int w, int h, Component label, int color, float glow, int mx, int my, Runnable action) {
        boolean over = mx >= x && mx < x + w && my >= y && my < y + h;
        g.fill(x, y, x + w, y + h, over ? alpha(color, 0.25F) : 0xFF07100B);
        frame(g, x, y, x + w, y + h, alpha(color, over ? 1.0F : 0.55F + 0.45F * glow));
        g.drawString(font, label, x + 6, y + 4, over ? 0xFFFFFFFF : color, false);
        hits.add(new Hit(x, y, x + w, y + h, action));
    }

    private void frame(GuiGraphics g, int x0, int y0, int x1, int y1, int color) {
        g.fill(x0, y0, x1, y0 + 1, color);
        g.fill(x0, y1 - 1, x1, y1, color);
        g.fill(x0, y0, x0 + 1, y1, color);
        g.fill(x1 - 1, y0, x1, y1, color);
    }

    /** A progress bar that grows smoothly to its value. */
    private void bar(GuiGraphics g, int x, int y, int w, int h, float value, String key, int color) {
        float v = anim.getOrDefault("bar:" + key, 0.0F);
        v += (value - v) * 0.15F;
        anim.put("bar:" + key, v);
        g.fill(x, y, x + w, y + h, 0xFF0E2218);
        g.fill(x, y, x + Math.round(w * Mth.clamp(v, 0, 1)), y + h, color);
    }

    private void drawSidebar(GuiGraphics g, int mx, int my, float t, float dt) {
        g.fill(0, TOP, side(), height, PANEL);
        g.fill(side() - 1, TOP, side(), height, ACCENT_DIM);
        g.drawString(font, Component.translatable("quest.tacztycoon.chapters"), 10, TOP + 6, DIM, false);
        List<QuestDefs.Chapter> chapters = QuestClient.defs().chapters;
        int rowH = 30;
        float maxScroll = Math.max(0, chapters.size() * rowH - (height - TOP - 24));
        sideScroll = Mth.clamp(sideScroll, 0, maxScroll);
        g.enableScissor(0, TOP + 18, side() - 1, height);
        for (int i = 0; i < chapters.size(); i++) {
            QuestDefs.Chapter c = chapters.get(i);
            int y = TOP + 20 + i * rowH - (int) sideScroll;
            // rows slide in one after another when the tablet opens
            float in = easeOut((t - 0.08F * i) / 0.4F);
            int x = (int) (-side() * (1 - in));
            boolean sel = chapter == c;
            boolean over = mx >= 0 && mx < side() - 1 && my >= y && my < y + rowH - 2 && my > TOP + 18;
            float hov = approach("side:" + c.id(), over || sel ? 1.0F : 0.0F, 14.0F, dt);
            g.fill(x, y, x + side() - 1, y + rowH - 2, alpha(ACCENT, 0.05F + 0.12F * hov + (sel ? 0.08F : 0)));
            if (sel) {
                g.fill(x, y, x + 3, y + rowH - 2, ACCENT);
            }
            int ox = x + 6 + (int) (4 * hov);
            g.renderItem(QuestClient.stack(c.icon(), 1), ox, y + 4);
            String name = c.title();
            int room = side() - ox - 22 - (QuestClient.claimableCount(c) > 0 ? 18 : 4);
            if (font.width(name) > room) {
                name = font.plainSubstrByWidth(name, room - 6) + "…";
            }
            g.drawString(font, name, ox + 20, y + 4, sel ? 0xFFFFFFFF : TEXT, false);
            int doneN = QuestClient.doneCount(c);
            int total = c.quests().size();
            bar(g, ox + 20, y + 16, side() - ox - 32, 3, total == 0 ? 0 : doneN / (float) total, "ch:" + c.id(),
                    doneN == total && total > 0 ? AMBER : ACCENT);
            g.pose().pushPose();
            g.pose().translate(ox + 20, y + 21, 0);
            g.pose().scale(0.75F, 0.75F, 1);
            g.drawString(font, doneN + "/" + total, 0, 0, DIM, false);
            g.pose().popPose();
            int claim = QuestClient.claimableCount(c);
            if (claim > 0) {
                float p = 0.5F + 0.5F * Mth.sin(t * 6 + i);
                String num = String.valueOf(claim);
                int bw = font.width(num) + 6;
                int bx = x + side() - 6 - bw;
                g.fill(bx, y + 3, bx + bw, y + 14, alpha(AMBER, 0.6F + 0.4F * p));
                g.drawString(font, num, bx + 3, y + 5, 0xFF1A1000, false);
            }
            final int rowY = y;
            if (rowY + rowH > TOP + 18) {
                hits.add(new Hit(0, Math.max(rowY, TOP + 18), side() - 1, rowY + rowH - 2, () -> {
                    if (chapter != c) {
                        selectChapter(c, false);
                        QuestClient.click();
                    }
                }));
            }
        }
        g.disableScissor();
    }

    private void drawMap(GuiGraphics g, int mx, int my, float t, float dt) {
        int x0 = mapX0(), y0 = mapY0(), y1 = mapY1();
        int x1 = panel > 0.01F && shown != null ? (int) (width - panelWidth() * easeOut(panel)) : mapX1();
        g.enableScissor(x0, y0, x1, y1);
        // grid that moves with the map
        float step = UNIT / 2 * zoom;
        if (step > 6) {
            float ox = sx(0) % step;
            float oy = sy(0) % step;
            int n = 0;
            for (float gx = x0 + (ox - x0 % step + step) % step; gx < x1; gx += step) {
                g.fill((int) gx, y0, (int) gx + 1, y1, (n++ % 2 == 0) ? 0x1A5CFF8A : 0x0D5CFF8A);
            }
            n = 0;
            for (float gy = y0 + (oy - y0 % step + step) % step; gy < y1; gy += step) {
                g.fill(x0, (int) gy, x1, (int) gy + 1, (n++ % 2 == 0) ? 0x1A5CFF8A : 0x0D5CFF8A);
            }
        }
        // the scan line
        float scan = (t * 0.25F) % 1.0F;
        int sy = y0 + (int) (scan * (y1 - y0));
        g.fill(x0, sy - 6, x1, sy, 0x085CFF8A);
        g.fill(x0, sy, x1, sy + 1, 0x225CFF8A);
        if (chapter == null) {
            g.disableScissor();
            return;
        }
        float since = (Util.getMillis() - chapterAt) / 1000.0F;
        List<QuestDefs.Quest> qs = chapter.quests();
        // links
        for (int i = 0; i < qs.size(); i++) {
            QuestDefs.Quest q = qs.get(i);
            for (String need : q.needs()) {
                QuestDefs.Quest p = QuestClient.defs().quest(need);
                if (p == null || !p.chapter().equals(chapter.id())) {
                    continue;
                }
                float draw = easeOut((since - 0.15F - i * 0.015F) / 0.35F);
                if (draw <= 0) {
                    continue;
                }
                boolean pd = QuestClient.isDone(p.id());
                boolean qd = QuestClient.isDone(q.id());
                float ax = sx(p.x() * UNIT), ay = sy(p.y() * UNIT), bx = sx(q.x() * UNIT), by = sy(q.y() * UNIT);
                bx = ax + (bx - ax) * draw;
                by = ay + (by - ay) * draw;
                if (pd && qd) {
                    line(g, ax, ay, bx, by, 2, ACCENT_DIM);
                } else if (pd) {
                    line(g, ax, ay, bx, by, 2, 0xFF1B3A2A);
                    dashes(g, ax, ay, bx, by, t, ACCENT);
                } else {
                    line(g, ax, ay, bx, by, 1, LOCKED);
                }
            }
        }
        // nodes
        hovered = null;
        boolean searching = search != null && !search.getValue().isBlank();
        for (int i = 0; i < qs.size(); i++) {
            QuestDefs.Quest q = qs.get(i);
            float cx = sx(q.x() * UNIT), cy = sy(q.y() * UNIT);
            float pop = easeBack((since - i * 0.025F) / 0.35F);
            if (pop <= 0.01F) {
                continue;
            }
            float half = NODE / 2.0F * zoom;
            boolean over = mx >= cx - half && mx < cx + half && my >= cy - half && my < cy + half && mx < x1
                    && my > y0 && mx > x0;
            if (over) {
                hovered = q;
            }
            float hov = approach("node:" + q.id(), over || q == selected ? 1.0F : 0.0F, 14.0F, dt);
            float scale = zoom * pop * (1.0F + 0.12F * hov);
            QuestClient.State st = QuestClient.state(q);
            boolean dim = searching && !matches(q);
            drawNode(g, q, st, cx, cy, scale, t, i, dim, searching && matches(q));
            if (pop > 0.9F && (over || q == selected || (zoom >= 1.0F && st != QuestClient.State.LOCKED))) {
                String label = q.title();
                int maxW = over || q == selected ? 200 : (int) (UNIT * zoom - 6);
                g.pose().pushPose();
                g.pose().translate(cx, cy + NODE / 2.0F * scale + 3, 0);
                g.pose().scale(0.7F, 0.7F, 1);
                if (font.width(label) * 0.7F > maxW) {
                    label = font.plainSubstrByWidth(label, (int) (maxW / 0.7F)) + "…";
                }
                int lc = st == QuestClient.State.LOCKED ? 0xFF4E6357 : st == QuestClient.State.CLAIMABLE ? AMBER : TEXT;
                g.drawCenteredString(font, label, 0, 0, dim ? alpha(lc, 0.3F) : lc);
                g.pose().popPose();
            }
        }
        // quests that finished with the book open burst into sparks
        if (!QuestClient.justFinished.isEmpty()) {
            int n = 0;
            long recent = Util.getMillis() - 15000L;
            for (Map.Entry<String, Long> e : QuestClient.justFinished.entrySet()) {
                QuestDefs.Quest q = QuestClient.defs().quest(e.getKey());
                if (q != null && q.chapter().equals(chapter.id()) && e.getValue() > recent && n++ < 3) {
                    burst(sx(q.x() * UNIT), sy(q.y() * UNIT));
                }
            }
            QuestClient.justFinished.clear();
        }
        g.disableScissor();
    }

    private void drawNode(GuiGraphics g, QuestDefs.Quest q, QuestClient.State st, float cx, float cy, float scale, float t, int i,
                          boolean dim, boolean match) {
        PoseStack pose = g.pose();
        pose.pushPose();
        pose.translate(cx, cy, 0);
        pose.scale(scale, scale, 1);
        int h = NODE / 2;
        int border = switch (st) {
            case LOCKED -> LOCKED;
            case AVAILABLE, IN_PROGRESS -> ACCENT;
            case CLAIMABLE -> AMBER;
            case DONE -> ACCENT_DIM;
        };
        float pulse = 0.5F + 0.5F * Mth.sin(t * 4 + i * 0.7F);
        if (st == QuestClient.State.AVAILABLE || st == QuestClient.State.IN_PROGRESS) {
            int r = h + 2 + (int) (pulse * 3);
            g.fill(-r, -r, r, r, alpha(ACCENT, 0.12F * (1 - pulse) + 0.04F));
        } else if (st == QuestClient.State.CLAIMABLE) {
            int r = h + 3;
            g.fill(-r, -r, r, r, alpha(AMBER, 0.15F + 0.2F * pulse));
        }
        if (match) {
            frame(g, -h - 4, -h - 4, h + 4, h + 4, alpha(CYAN, 0.6F + 0.4F * pulse));
        }
        g.fill(-h, -h, h, h, st == QuestClient.State.LOCKED ? 0xFF0A120E : 0xFF0D1D15);
        // a chamfered frame
        frame(g, -h, -h, h, h, border);
        if (q == selected) {
            int s2 = h + 4;
            int len = 5;
            int c = 0xFFFFFFFF;
            g.fill(-s2, -s2, -s2 + len, -s2 + 1, c);
            g.fill(-s2, -s2, -s2 + 1, -s2 + len, c);
            g.fill(s2 - len, -s2, s2, -s2 + 1, c);
            g.fill(s2 - 1, -s2, s2, -s2 + len, c);
            g.fill(-s2, s2 - 1, -s2 + len, s2, c);
            g.fill(-s2, s2 - len, -s2 + 1, s2, c);
            g.fill(s2 - len, s2 - 1, s2, s2, c);
            g.fill(s2 - 1, s2 - len, s2, s2, c);
        }
        g.renderItem(QuestClient.stack(q.icon(), 1), -8, -8);
        pose.translate(0, 0, 200);
        if (st == QuestClient.State.LOCKED || dim) {
            g.fill(-h + 1, -h + 1, h - 1, h - 1, 0xA0050A07);
        }
        if (st == QuestClient.State.DONE) {
            g.drawString(font, "✔", h - 7, h - 9, ACCENT, true);
        } else if (st == QuestClient.State.IN_PROGRESS) {
            float f = QuestClient.fraction(q);
            g.fill(-h + 2, h - 3, h - 2, h - 1, 0xFF0E2218);
            g.fill(-h + 2, h - 3, -h + 2 + Math.round((NODE - 4) * f), h - 1, CYAN);
        } else if (st == QuestClient.State.CLAIMABLE) {
            float bob = Mth.sin(t * 6 + i) * 2;
            g.drawCenteredString(font, "!", 0, (int) (-h - 11 + bob), AMBER);
        }
        pose.popPose();
    }

    private void line(GuiGraphics g, float x0, float y0, float x1, float y1, int w, int color) {
        float dx = x1 - x0, dy = y1 - y0;
        float len = (float) Math.sqrt(dx * dx + dy * dy);
        if (len < 0.5F) {
            return;
        }
        PoseStack pose = g.pose();
        pose.pushPose();
        pose.translate(x0, y0, 0);
        pose.mulPose(Axis.ZP.rotation((float) Math.atan2(dy, dx)));
        g.fill(0, -w / 2, Math.round(len), -w / 2 + w, color);
        pose.popPose();
    }

    /** Little packets of light running along a line from the unlocked quest to the one it opened. */
    private void dashes(GuiGraphics g, float x0, float y0, float x1, float y1, float t, int color) {
        float dx = x1 - x0, dy = y1 - y0;
        float len = (float) Math.sqrt(dx * dx + dy * dy);
        if (len < 2) {
            return;
        }
        PoseStack pose = g.pose();
        pose.pushPose();
        pose.translate(x0, y0, 0);
        pose.mulPose(Axis.ZP.rotation((float) Math.atan2(dy, dx)));
        float period = 14.0F;
        float off = (t * 24.0F) % period;
        for (float s = off; s < len; s += period) {
            int a = Math.round(s);
            g.fill(a, -1, Math.min(Math.round(len), a + 5), 1, color);
        }
        pose.popPose();
    }

    private void drawDetail(GuiGraphics g, int mx, int my, float t, float dt) {
        QuestDefs.Quest q = shown;
        int pw = panelWidth();
        float e = easeOut(panel);
        int x0 = (int) (width - pw * e);
        int y0 = TOP;
        g.fill(x0, y0, width, height, PANEL2);
        g.fill(x0, y0, x0 + 1, height, ACCENT);
        g.enableScissor(x0 + 1, y0, width, height);
        int x = x0 + 10;
        int w = pw - 20;
        float yy = y0 + 10 - detailScroll;
        QuestClient.State st = QuestClient.state(q);
        // header
        g.pose().pushPose();
        g.pose().translate(x, yy, 0);
        g.pose().scale(1.5F, 1.5F, 1);
        g.renderItem(QuestClient.stack(q.icon(), 1), 0, 0);
        g.pose().popPose();
        int ty = (int) yy;
        for (FormattedCharSequence l : font.split(Component.literal(q.title()), w - 30)) {
            g.drawString(font, l, x + 30, ty, ACCENT, false);
            ty += 10;
        }
        if (!q.subtitle().isEmpty()) {
            g.drawString(font, font.plainSubstrByWidth(q.subtitle(), w - 30), x + 30, ty, DIM, false);
            ty += 10;
        }
        yy = Math.max(ty, yy + 26) + 4;
        Component stt = stateText(st);
        int sw = font.width(stt) + 8;
        int pillColor = switch (st) {
            case LOCKED -> LOCKED;
            case CLAIMABLE -> AMBER;
            case IN_PROGRESS -> CYAN;
            default -> ACCENT_DIM;
        };
        g.fill(x, (int) yy, x + sw, (int) yy + 12, alpha(pillColor, 0.25F));
        frame(g, x, (int) yy, x + sw, (int) yy + 12, pillColor);
        g.drawString(font, stt, x + 4, (int) yy + 2, 0xFFFFFFFF, false);
        // close
        int cx = width - 18;
        int cy = y0 + 6;
        boolean overX = mx >= cx && mx < cx + 12 && my >= cy && my < cy + 12;
        g.drawString(font, "✖", cx + 2, cy + 2, overX ? 0xFFFFFFFF : DIM, false);
        hits.add(new Hit(cx, cy, cx + 12, cy + 12, () -> select(null)));
        yy += 18;
        if (st == QuestClient.State.LOCKED) {
            g.drawString(font, Component.translatable("quest.tacztycoon.needs"), x, (int) yy, DIM, false);
            yy += 11;
            for (String n : q.needs()) {
                QuestDefs.Quest p = QuestClient.defs().quest(n);
                if (p == null) {
                    continue;
                }
                boolean d = QuestClient.isDone(n);
                int ly = (int) yy;
                boolean over = mx >= x && mx < x + w && my >= ly && my < ly + 10;
                g.drawString(font, (d ? "✔ " : "▸ ") + p.title(), x + 4, ly, d ? ACCENT_DIM : over ? 0xFFFFFFFF : AMBER, false);
                hits.add(new Hit(x, ly, x + w, ly + 10, () -> focus(p)));
                yy += 11;
            }
            yy += 4;
        }
        for (String line : q.text()) {
            if (line.isEmpty()) {
                yy += 5;
                continue;
            }
            for (FormattedCharSequence l : font.split(Component.literal(line), w)) {
                g.drawString(font, l, x, (int) yy, TEXT, false);
                yy += 10;
            }
        }
        yy += 6;
        // objectives
        if (!q.tasks().isEmpty()) {
            yy = header(g, x, w, yy, Component.translatable("quest.tacztycoon.objectives"));
            int[] prog = QuestClient.progress(q.id());
            boolean done = QuestClient.isDone(q.id());
            for (int i = 0; i < q.tasks().size(); i++) {
                QuestDefs.Task task = q.tasks().get(i);
                int need = QuestClient.need(task);
                int have = done ? need : prog != null && i < prog.length ? prog[i] : 0;
                int ry = (int) yy;
                ItemStack icon = taskIcon(task);
                Component desc = taskText(task);
                List<FormattedCharSequence> dl = font.split(desc, w - 62);
                int nl = Math.min(2, dl.size());
                int rh = 12 + nl * 10;
                g.fill(x, ry, x + w, ry + rh, 0x22000000);
                g.renderItem(icon, x + 3, ry + (rh - 16) / 2);
                for (int li = 0; li < nl; li++) {
                    g.drawString(font, dl.get(li), x + 23, ry + 3 + li * 10, have >= need ? ACCENT_DIM : TEXT, false);
                }
                bar(g, x + 23, ry + rh - 6, w - 62, 3, have / (float) need, q.id() + "#" + i, have >= need ? ACCENT : CYAN);
                String cnt = have >= need ? "✔" : have + "/" + need;
                g.drawString(font, cnt, x + w - 4 - font.width(cnt), ry + rh / 2 - 4, have >= need ? ACCENT : DIM, false);
                if (task.type().equals("check") && have < need && st != QuestClient.State.LOCKED) {
                    int bx = x + w - 34;
                    ry += (rh - 22) / 2;
                    boolean over = mx >= bx && mx < bx + 30 && my >= ry + 2 && my < ry + 20;
                    float p = 0.5F + 0.5F * Mth.sin(t * 5);
                    g.fill(bx, ry + 2, bx + 30, ry + 20, over ? alpha(ACCENT, 0.4F) : alpha(ACCENT, 0.12F + 0.1F * p));
                    frame(g, bx, ry + 2, bx + 30, ry + 20, ACCENT);
                    g.drawCenteredString(font, Component.translatable("quest.tacztycoon.tick"), bx + 15, ry + 7, 0xFFFFFFFF);
                    final int ti = i;
                    hits.add(new Hit(bx, ry + 2, bx + 30, ry + 20, () -> QuestClient.check(q, ti)));
                }
                if (mx >= x && mx < x + 20 && my >= (int) yy && my < (int) yy + rh && !icon.isEmpty()) {
                    final ItemStack tipStack = icon;
                    deferred = () -> g.renderTooltip(font, tipStack, mx, my);
                }
                yy += rh + 3;
            }
            yy += 4;
        }
        // rewards
        if (!q.rewards().isEmpty()) {
            yy = header(g, x, w, yy, Component.translatable("quest.tacztycoon.rewards"));
            int rx = x;
            int ry = (int) yy;
            for (QuestDefs.Reward r : q.rewards()) {
                ItemStack s;
                String label = null;
                switch (r.type()) {
                    case "item" -> s = QuestClient.stack(r.target(), r.count());
                    case "xp" -> {
                        s = new ItemStack(Items.EXPERIENCE_BOTTLE);
                        label = "+" + r.count() + "L";
                    }
                    case "cash" -> {
                        s = QuestClient.stack("tacztycoon:cash_bundle", 1);
                        label = "$" + String.format("%,d", r.count());
                    }
                    default -> s = ItemStack.EMPTY;
                }
                int cw = label == null ? 22 : Math.max(22, 20 + font.width(label));
                if (rx + cw > x + w) {
                    rx = x;
                    ry += 22;
                }
                g.fill(rx, ry, rx + cw - 2, ry + 20, 0x22000000);
                frame(g, rx, ry, rx + cw - 2, ry + 20, alpha(AMBER, 0.4F));
                g.renderItem(s, rx + 2, ry + 2);
                if (label == null) {
                    g.renderItemDecorations(font, s, rx + 2, ry + 2);
                } else {
                    g.drawString(font, label, rx + 19, ry + 6, AMBER, false);
                }
                if (mx >= rx && mx < rx + cw - 2 && my >= ry && my < ry + 20 && label == null) {
                    final ItemStack tipStack = s;
                    deferred = () -> g.renderTooltip(font, tipStack, mx, my);
                }
                rx += cw + 2;
            }
            yy = ry + 26;
        }
        // buttons
        int by = (int) yy + 2;
        if (st == QuestClient.State.CLAIMABLE) {
            float p = 0.5F + 0.5F * Mth.sin(t * 6);
            final int burstY = by + 9;
            button(g, x, by, w, 18, Component.translatable("quest.tacztycoon.claim"), AMBER, p, mx, my, () -> {
                QuestClient.claim(q);
                burst(x + w / 2.0F, burstY);
                QuestClient.click();
            });
            by += 22;
        }
        if (st != QuestClient.State.DONE) {
            boolean tracked = q.id().equals(QuestClient.tracked());
            button(g, x, by, w, 16, Component.translatable(tracked ? "quest.tacztycoon.untrack" : "quest.tacztycoon.track"),
                    tracked ? CYAN : ACCENT_DIM, 1.0F, mx, my, () -> {
                        QuestClient.track(tracked ? "" : q.id());
                        QuestClient.click();
                    });
            by += 20;
        }
        float contentH = by - (y0 + 10 - detailScroll) + 10;
        detailMax = Math.max(0, contentH - (height - y0));
        g.disableScissor();
    }

    private Runnable deferred;
    private float detailMax;

    private float header(GuiGraphics g, int x, int w, float yy, Component title) {
        g.drawString(font, title, x, (int) yy, ACCENT, false);
        int tw = font.width(title);
        g.fill(x + tw + 4, (int) yy + 4, x + w, (int) yy + 5, ACCENT_DIM);
        return yy + 13;
    }

    private ItemStack taskIcon(QuestDefs.Task task) {
        switch (task.type()) {
            case "item":
                return QuestClient.stack(task.target(), 1);
            case "kill": {
                EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.tryParse(task.target()));
                SpawnEggItem egg = SpawnEggItem.byId(type);
                return egg != null ? new ItemStack(egg) : new ItemStack(Items.IRON_SWORD);
            }
            case "advancement": {
                Advancement a = advancement(task.target());
                return a != null && a.getDisplay() != null ? a.getDisplay().getIcon() : new ItemStack(Items.KNOWLEDGE_BOOK);
            }
            case "dimension":
                return new ItemStack(task.target().contains("nether") ? Items.NETHERRACK : task.target().contains("end") ? Items.END_STONE
                        : task.target().contains("moon") ? Items.WHITE_CONCRETE : Items.GRASS_BLOCK);
            default:
                return new ItemStack(Items.WRITABLE_BOOK);
        }
    }

    private Component taskText(QuestDefs.Task task) {
        switch (task.type()) {
            case "item": {
                ItemStack s = QuestClient.stack(task.target(), 1);
                Component name = task.target().startsWith("#")
                        ? Component.translatable("quest.tacztycoon.task.any", s.getHoverName()) : s.getHoverName();
                return Component.translatable("quest.tacztycoon.task.item", task.count(), name);
            }
            case "kill": {
                EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.tryParse(task.target()));
                return Component.translatable("quest.tacztycoon.task.kill", task.count(), type.getDescription());
            }
            case "advancement": {
                Advancement a = advancement(task.target());
                return Component.translatable("quest.tacztycoon.task.advancement",
                        a != null && a.getDisplay() != null ? a.getDisplay().getTitle() : Component.literal(task.target()));
            }
            case "dimension": {
                String path = ResourceLocation.tryParse(task.target()) == null ? task.target()
                        : ResourceLocation.tryParse(task.target()).getPath().replace('_', ' ');
                String nice = path.isEmpty() ? path : Character.toUpperCase(path.charAt(0)) + path.substring(1);
                return Component.translatable("quest.tacztycoon.task.dimension", nice);
            }
            default:
                return Component.translatable("quest.tacztycoon.task.check");
        }
    }

    private static Advancement advancement(String id) {
        Minecraft mc = Minecraft.getInstance();
        ResourceLocation rl = ResourceLocation.tryParse(id);
        if (mc.player == null || rl == null) {
            return null;
        }
        return mc.player.connection.getAdvancements().getAdvancements().get(rl);
    }

    private void burst(float x, float y) {
        for (int i = 0; i < 28; i++) {
            double a = random.nextDouble() * Math.PI * 2;
            float v = 40 + random.nextFloat() * 90;
            particles.add(new float[]{x, y, (float) Math.cos(a) * v, (float) Math.sin(a) * v - 30, 1.0F, random.nextBoolean() ? 1 : 0});
        }
    }

    private void drawParticles(GuiGraphics g, float dt) {
        for (int i = particles.size() - 1; i >= 0; i--) {
            float[] p = particles.get(i);
            p[0] += p[2] * dt;
            p[1] += p[3] * dt;
            p[3] += 120 * dt;
            p[4] -= dt * 1.2F;
            if (p[4] <= 0) {
                particles.remove(i);
                continue;
            }
            int c = alpha(p[5] > 0 ? AMBER : ACCENT, p[4]);
            g.pose().pushPose();
            g.pose().translate(0, 0, 400);
            g.fill((int) p[0], (int) p[1], (int) p[0] + 2, (int) p[1] + 2, c);
            g.pose().popPose();
        }
    }

    // ------------------------------------------------------------------------------------------------ input
    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (super.mouseClicked(mx, my, button)) {
            return true;
        }
        if (search != null && !(mx >= search.getX() - 4 && mx < width - 10 && my >= 7 && my < 25)) {
            search.setFocused(false);
        }
        if (button == 0) {
            for (int i = hits.size() - 1; i >= 0; i--) {
                if (hits.get(i).in(mx, my)) {
                    hits.get(i).action().run();
                    return true;
                }
            }
        }
        boolean inPanel = panel > 0.5F && mx >= width - panelWidth();
        if (!inPanel && mx >= mapX0() && my >= mapY0()) {
            if (hovered != null && button == 0) {
                select(hovered == selected ? null : hovered);
                return true;
            }
            pressedOnMap = true;
            dragging = false;
            pressX = mx;
            pressY = my;
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (pressedOnMap) {
            if (Math.abs(mx - pressX) + Math.abs(my - pressY) > 3) {
                dragging = true;
            }
            if (dragging) {
                tPanX -= dx / zoom;
                tPanY -= dy / zoom;
                panX = tPanX;
                panY = tPanY;
            }
            return true;
        }
        return super.mouseDragged(mx, my, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        if (pressedOnMap && !dragging && button == 0) {
            select(null);
        }
        pressedOnMap = false;
        dragging = false;
        return super.mouseReleased(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        if (mx < side()) {
            sideScroll -= (float) delta * 18;
            return true;
        }
        if (panel > 0.5F && mx >= width - panelWidth()) {
            detailScroll = Mth.clamp(detailScroll - (float) delta * 16, 0, detailMax);
            return true;
        }
        // zoom towards the cursor
        float old = tZoom;
        tZoom = Mth.clamp(tZoom * (delta > 0 ? 1.15F : 1 / 1.15F), 0.45F, 2.0F);
        float cx = (mapX0() + mapX1()) / 2.0F, cy = (mapY0() + mapY1()) / 2.0F;
        float wx = tPanX + ((float) mx - cx) / old;
        float wy = tPanY + ((float) my - cy) / old;
        tPanX = wx - ((float) mx - cx) / tZoom;
        tPanY = wy - ((float) my - cy) / tZoom;
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (search != null && search.isFocused()) {
            if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
                for (QuestDefs.Chapter c : QuestClient.defs().chapters) {
                    for (QuestDefs.Quest q : c.quests()) {
                        if (matches(q)) {
                            focus(q);
                            search.setFocused(false);
                            return true;
                        }
                    }
                }
                return true;
            }
            if (key == GLFW.GLFW_KEY_ESCAPE) {
                search.setFocused(false);
                return true;
            }
            return search.keyPressed(key, scan, mods) || true;
        }
        if (QuestClient.OPEN.matches(key, scan)) {
            onClose();
            return true;
        }
        List<QuestDefs.Chapter> cs = QuestClient.defs().chapters;
        switch (key) {
            case GLFW.GLFW_KEY_TAB -> {
                if (!cs.isEmpty()) {
                    int i = Math.max(0, cs.indexOf(chapter));
                    selectChapter(cs.get(((mods & GLFW.GLFW_MOD_SHIFT) != 0 ? i - 1 + cs.size() : i + 1) % cs.size()), false);
                    QuestClient.click();
                }
                return true;
            }
            case GLFW.GLFW_KEY_SPACE, GLFW.GLFW_KEY_N -> {
                focus(nextObjective());
                return true;
            }
            case GLFW.GLFW_KEY_F -> {
                if ((mods & GLFW.GLFW_MOD_CONTROL) != 0 && search != null) {
                    setFocused(search);
                    search.setFocused(true);
                    return true;
                }
            }
            case GLFW.GLFW_KEY_LEFT, GLFW.GLFW_KEY_A -> {
                tPanX -= 60 / tZoom;
                return true;
            }
            case GLFW.GLFW_KEY_RIGHT, GLFW.GLFW_KEY_D -> {
                tPanX += 60 / tZoom;
                return true;
            }
            case GLFW.GLFW_KEY_UP, GLFW.GLFW_KEY_W -> {
                tPanY -= 60 / tZoom;
                return true;
            }
            case GLFW.GLFW_KEY_DOWN, GLFW.GLFW_KEY_S -> {
                tPanY += 60 / tZoom;
                return true;
            }
            default -> {
            }
        }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

}
