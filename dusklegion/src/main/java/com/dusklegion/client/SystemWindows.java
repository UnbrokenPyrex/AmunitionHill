package com.dusklegion.client;

import com.dusklegion.data.HunterRank;
import com.dusklegion.gate.GateTier;
import com.dusklegion.network.QuestPacket;
import com.dusklegion.network.SystemPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraftforge.client.gui.overlay.IGuiOverlay;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/**
 * The System: translucent blue windows that pop up in front of you with a chime (a level gained, a skill acquired, a
 * quest arrived, a warning), one at a time, and a quest window at the side while a daily quest is open.
 */
public final class SystemWindows {
    private static final int CYAN = 0x5FD0FF, PALE = 0xCDEFFF, RED = 0xFF5A5A, GREEN = 0x7CF0A0;
    private static final long LIFE = 4600L, IN = 220L, OUT = 380L;

    private record Win(String head, boolean warning, List<Line> lines, long life) {
    }

    private record Line(Component text, int color, float scale) {
    }

    private static final Deque<Win> QUEUE = new ArrayDeque<>();
    private static Win showing;
    private static long shownAt;
    private static QuestPacket quest;
    private static long questAt;
    private static long questDoneAt = -1L;

    private SystemWindows() {
    }

    public static void clear() {
        QUEUE.clear();
        showing = null;
        quest = null;
    }

    private static Line line(String key, Object... args) {
        return new Line(Component.translatable(key, args), PALE, 1.0F);
    }

    private static Line big(Component c, int color) {
        return new Line(c, color, 1.5F);
    }

    public static void push(SystemPacket m) {
        List<Line> l = new ArrayList<>();
        String head;
        boolean warn = false;
        long life = LIFE;
        switch (m.kind()) {
            case SystemPacket.LEVEL_UP -> {
                head = "system.dusklegion.head.level_up";
                l.add(line("system.dusklegion.level_up"));
                l.add(big(Component.translatable("system.dusklegion.level", m.n()), CYAN));
                l.add(line("system.dusklegion.points", m.a()));
            }
            case SystemPacket.SKILL -> {
                head = "system.dusklegion.head.notice";
                l.add(line("system.dusklegion.skill"));
                l.add(big(Component.literal("[").append(Component.translatable("ability.dusklegion." + m.a())).append("]"), 0xE8B04A));
                l.add(line("system.dusklegion.skill_hint"));
            }
            case SystemPacket.RANK -> {
                head = "system.dusklegion.head.rank";
                l.add(line("system.dusklegion.rank"));
                int r = Mth.clamp(m.n(), 0, HunterRank.LETTERS.length - 1);
                l.add(big(Component.translatable("system.dusklegion.rank_name", HunterRank.LETTERS[r]), HunterRank.COLORS[r]));
            }
            case SystemPacket.QUEST_NEW -> {
                head = "system.dusklegion.head.quest";
                l.add(line("system.dusklegion.quest_new"));
                l.add(big(Component.translatable("system.dusklegion.quest_name"), CYAN));
                String[] g = m.a().split(",");
                if (g.length == 4) {
                    l.add(line("system.dusklegion.quest_tasks", g[0], g[1], g[2], g[3]));
                }
                l.add(new Line(Component.translatable("system.dusklegion.quest_warn"), RED, 1.0F));
                life = 6500L;
            }
            case SystemPacket.QUEST_DONE -> {
                head = "system.dusklegion.head.quest_done";
                l.add(line("system.dusklegion.quest_done"));
                l.add(new Line(Component.translatable("system.dusklegion.reward_xp", m.a()), GREEN, 1.0F));
                l.add(new Line(Component.translatable("system.dusklegion.reward_points", m.b()), GREEN, 1.0F));
                l.add(line("system.dusklegion.streak", m.n()));
            }
            case SystemPacket.QUEST_FAILED -> {
                head = "system.dusklegion.head.warning";
                warn = true;
                l.add(line("system.dusklegion.quest_failed"));
            }
            case SystemPacket.PENALTY -> {
                head = "system.dusklegion.head.penalty";
                warn = true;
                l.add(big(Component.translatable("system.dusklegion.penalty_name"), RED));
                l.add(line("system.dusklegion.penalty"));
            }
            case SystemPacket.PENALTY_ZONE -> {
                head = "system.dusklegion.head.penalty";
                warn = true;
                l.add(line("system.dusklegion.penalty_zone_intro"));
                l.add(big(Component.translatable("system.dusklegion.penalty_zone"), RED));
                l.add(line("system.dusklegion.penalty_zone_goal", m.n() / 60, String.format(java.util.Locale.ROOT, "%02d", m.n() % 60)));
                life = 6000L;
            }
            case SystemPacket.PENALTY_DONE -> {
                head = "system.dusklegion.head.notice";
                l.add(line("system.dusklegion.penalty_done"));
            }
            case SystemPacket.BOSS -> {
                head = "system.dusklegion.head.warning";
                warn = true;
                l.add(line("system.dusklegion.boss"));
                GateTier t = GateTier.byIndex(m.n());
                l.add(big(name(m.a()), t.color));
                l.add(line("system.dusklegion.boss_hint"));
                life = 5200L;
            }
            case SystemPacket.BOSS_RAGE -> {
                head = "system.dusklegion.head.warning";
                warn = true;
                l.add(big(Component.translatable("system.dusklegion.rage", name(m.a())), RED));
                l.add(line("system.dusklegion.rage_hint"));
                life = 3200L;
            }
            default -> {
                head = "system.dusklegion.head.notice";
                l.add(line(m.a(), m.b()));
            }
        }
        QUEUE.add(new Win(head, warn, l, life));
        while (QUEUE.size() > 6) {
            QUEUE.poll();
        }
    }

    private static Component name(String s) {
        return s.startsWith("entity.") ? Component.translatable(s) : Component.literal(s);
    }

    public static void quest(QuestPacket m) {
        if (m.done() && (quest == null || !quest.done())) {
            questDoneAt = net.minecraft.Util.getMillis();
        }
        quest = m;
        questAt = net.minecraft.Util.getMillis();
    }

    public static final IGuiOverlay OVERLAY = (gui, g, partial, width, height) -> {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.player == null) {
            return;
        }
        long now = net.minecraft.Util.getMillis();
        if (showing != null && now - shownAt > showing.life) {
            showing = null;
        }
        if (showing == null && !QUEUE.isEmpty()) {
            showing = QUEUE.poll();
            shownAt = now;
            mc.getSoundManager().play(SimpleSoundInstance.forUI(showing.warning ? SoundEvents.NOTE_BLOCK_BASS.get() : SoundEvents.AMETHYST_BLOCK_CHIME,
                    showing.warning ? 0.6F : 1.7F, 0.9F));
            if (!showing.warning) {
                mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_CHIME.get(), 1.8F, 0.5F));
            }
        }
        // the quest window first: a System window that pops up goes over it
        if (quest != null && quest.active() && com.dusklegion.config.DLConfig.CLIENT.questTracker.get()) {
            tracker(g, mc.font, now, width, height);
        }
        if (showing != null) {
            g.pose().pushPose();
            g.pose().translate(0.0F, 0.0F, 200.0F);
            window(g, mc.font, showing, now - shownAt, width, height);
            g.pose().popPose();
        }
    };

    private static void window(GuiGraphics g, Font font, Win w, long age, int width, int height) {
        float a = age < IN ? age / (float) IN : age > w.life - OUT ? Math.max(0.0F, (w.life - age) / (float) OUT) : 1.0F;
        float grow = age < IN ? 0.92F + 0.08F * (age / (float) IN) : 1.0F;
        int textW = 120;
        for (Line l : w.lines) {
            textW = Math.max(textW, (int) (font.width(l.text) * l.scale));
        }
        int pw = textW + 36;
        int ph = 26;
        for (Line l : w.lines) {
            ph += (int) (11 * l.scale) + 2;
        }
        ph += 6;
        int cx = width / 2;
        int y = (int) (height * 0.16F);
        int border = w.warning ? RED : CYAN;
        g.pose().pushPose();
        g.pose().translate(cx, y + ph / 2.0F, 0.0F);
        g.pose().scale(grow, grow, 1.0F);
        g.pose().translate(-cx, -(y + ph / 2.0F), 0.0F);
        int x0 = cx - pw / 2, x1 = cx + pw / 2, y1 = y + ph;
        panel(g, x0, y, x1, y1, border, a);
        // the header: an alert mark and the title, letter-spaced
        int al = (int) (a * 255) << 24;
        String head = Component.translatable(w.head).getString();
        int hw = spacedWidth(font, head) + 16;
        int hx = cx - hw / 2;
        g.fill(hx, y + 7, hx + 11, y + 18, al | 0x101A2A);
        outline(g, hx, y + 7, hx + 11, y + 18, al | border);
        g.drawString(font, "!", hx + 4, y + 9, al | border, false);
        spaced(g, font, head, hx + 16, y + 9, al | border);
        g.fill(x0 + 10, y + 22, x1 - 10, y + 23, ((int) (a * 120) << 24) | border);
        int ly = y + 28;
        for (Line l : w.lines) {
            g.pose().pushPose();
            g.pose().translate(cx, ly, 0.0F);
            g.pose().scale(l.scale, l.scale, 1.0F);
            g.drawString(font, l.text, -font.width(l.text) / 2, 0, al | l.color, true);
            g.pose().popPose();
            ly += (int) (11 * l.scale) + 2;
        }
        g.pose().popPose();
    }

    /** A System panel: glow, translucent navy, scanlines, a thin border and bright corner brackets. */
    static void panel(GuiGraphics g, int x0, int y0, int x1, int y1, int border, float a) {
        int ga = (int) (a * 28);
        g.fill(x0 - 3, y0 - 3, x1 + 3, y1 + 3, (ga << 24) | border);
        g.fill(x0 - 1, y0 - 1, x1 + 1, y1 + 1, ((int) (a * 46) << 24) | border);
        g.fillGradient(x0, y0, x1, y1, ((int) (a * 225) << 24) | 0x0B1A2E, ((int) (a * 225) << 24) | 0x060E18);
        for (int yy = y0 + 2; yy < y1 - 1; yy += 3) {
            g.fill(x0 + 1, yy, x1 - 1, yy + 1, ((int) (a * 12) << 24) | 0xFFFFFF);
        }
        outline(g, x0, y0, x1, y1, ((int) (a * 200) << 24) | border);
        int c = ((int) (a * 255) << 24) | 0xE6F8FF;
        int k = 7;
        g.fill(x0 - 1, y0 - 1, x0 + k, y0 + 1, c);
        g.fill(x0 - 1, y0 - 1, x0 + 1, y0 + k, c);
        g.fill(x1 - k, y0 - 1, x1 + 1, y0 + 1, c);
        g.fill(x1 - 1, y0 - 1, x1 + 1, y0 + k, c);
        g.fill(x0 - 1, y1 - 1, x0 + k, y1 + 1, c);
        g.fill(x0 - 1, y1 - k, x0 + 1, y1 + 1, c);
        g.fill(x1 - k, y1 - 1, x1 + 1, y1 + 1, c);
        g.fill(x1 - 1, y1 - k, x1 + 1, y1 + 1, c);
    }

    private static void outline(GuiGraphics g, int x0, int y0, int x1, int y1, int c) {
        g.fill(x0, y0, x1, y0 + 1, c);
        g.fill(x0, y1 - 1, x1, y1, c);
        g.fill(x0, y0, x0 + 1, y1, c);
        g.fill(x1 - 1, y0, x1, y1, c);
    }

    private static int spacedWidth(Font font, String s) {
        int w = 0;
        for (int i = 0; i < s.length(); i++) {
            w += font.width(String.valueOf(s.charAt(i))) + 1;
        }
        return w;
    }

    private static void spaced(GuiGraphics g, Font font, String s, int x, int y, int color) {
        for (int i = 0; i < s.length(); i++) {
            String ch = String.valueOf(s.charAt(i));
            g.drawString(font, ch, x, y, color, false);
            x += font.width(ch) + 1;
        }
    }

    /** The quest window: the day's tasks, how far each has come, the time left. Small, at the right, under a minimap. */
    private static void tracker(GuiGraphics g, Font font, long now, int width, int height) {
        QuestPacket q = quest;
        if (q.done() && questDoneAt > 0 && now - questDoneAt > 30000L) {
            return; // done: shown for half a minute, then out of the way until tomorrow's
        }
        long leftTicks = Math.max(0L, q.ticksLeft() - (now - questAt) / 50L);
        long secs = leftTicks / 20L;
        String[] keys = {"sprint", "kills", "crouch", "jumps"};
        final float sc = 0.62F;
        int w = 112, rowH = 11;
        int h = 16 + keys.length * rowH + 3;
        int x0 = width - w - 4, y0 = Math.max(4, (int) (height * 0.40F) - 10);
        panel(g, x0, y0, x0 + w, y0 + h, q.done() ? GREEN : CYAN, 0.85F);
        int inner = (int) ((w - 10) / sc);
        g.pose().pushPose();
        g.pose().translate(x0 + 5, y0 + 5, 0.0F);
        g.pose().scale(sc, sc, 1.0F);
        g.drawString(font, Component.translatable("system.dusklegion.tracker"), 0, 0, 0xFF000000 | CYAN, false);
        String time = q.done() ? Component.translatable("system.dusklegion.tracker_done").getString()
                : String.format(java.util.Locale.ROOT, "%02d:%02d", secs / 60L, secs % 60L);
        g.drawString(font, time, inner - font.width(time), 0, 0xFF000000 | (q.done() ? GREEN : secs < 120 ? RED : PALE), false);
        g.pose().popPose();
        g.fill(x0 + 4, y0 + 12, x0 + w - 4, y0 + 13, 0x805FD0FF);
        for (int i = 0; i < keys.length && i < q.goals().length; i++) {
            int ry = y0 + 16 + i * rowH;
            int have = q.progress()[i], need = q.goals()[i];
            boolean ok = have >= need;
            int c = 0xFF000000 | (ok ? GREEN : PALE);
            g.pose().pushPose();
            g.pose().translate(x0 + 5, ry, 0.0F);
            g.pose().scale(sc, sc, 1.0F);
            g.drawString(font, Component.translatable("system.dusklegion.task." + keys[i]), 0, 0, c, false);
            String n = Math.min(have, need) + "/" + need;
            g.drawString(font, n, inner - font.width(n), 0, c, false);
            g.pose().popPose();
            int bw = w - 10;
            g.fill(x0 + 5, ry + 6, x0 + 5 + bw, ry + 8, 0x60000000);
            g.fill(x0 + 5, ry + 6, x0 + 5 + Math.round(bw * Math.min(1.0F, have / (float) Math.max(1, need))), ry + 8, 0xFF000000 | (ok ? GREEN : CYAN));
        }
    }
}
