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
    private static final int CYAN = 0x5FD0FF, PALE = 0xCDEFFF, RED = 0xFF5A5A, GREEN = 0x7CF0A0, GOLD = 0xFFD27A;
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

    /** A gate kind's colour, lifted toward white so it reads on the window. */
    private static int lighten(int c) {
        int r = c >> 16 & 255, g = c >> 8 & 255, b = c & 255;
        return (r + (255 - r) * 45 / 100) << 16 | (g + (255 - g) * 45 / 100) << 8 | (b + (255 - b) * 45 / 100);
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
                // a = today's quest ids
                head = "system.dusklegion.head.quest";
                l.add(line("system.dusklegion.quest_new"));
                String[] ids = m.a().split(",");
                for (int i = 0; i < ids.length; i++) {
                    if (ids[i].isEmpty()) {
                        continue;
                    }
                    l.add(new Line(Component.translatable("quest.dusklegion.stars." + Math.min(3, i + 1)).append("  ")
                            .append(Component.translatable("quest.dusklegion." + ids[i])), i == 2 ? GOLD : CYAN, 1.0F));
                }
                l.add(line("system.dusklegion.quest_where", BindClient.LEGION.getTranslatedKeyMessage()));
                life = 6500L;
            }
            case SystemPacket.QUEST_DONE -> {
                // a = quest id, b = "xp,item,count,cash", n = stars
                head = "system.dusklegion.head.quest_done";
                l.add(line("system.dusklegion.quest_done"));
                l.add(big(Component.translatable("quest.dusklegion." + m.a()), CYAN));
                String[] f = m.b().split(",", -1);
                if (f.length == 4) {
                    l.add(new Line(Component.translatable("system.dusklegion.reward_xp", f[0]), GREEN, 1.0F));
                    net.minecraft.resources.ResourceLocation rl = f[1].isEmpty() ? null : net.minecraft.resources.ResourceLocation.tryParse(f[1]);
                    net.minecraft.world.item.Item item = rl == null ? null : net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(rl);
                    if (item != null && item != net.minecraft.world.item.Items.AIR && !"0".equals(f[2])) {
                        l.add(new Line(Component.translatable("system.dusklegion.reward_item", new net.minecraft.world.item.ItemStack(item).getHoverName(), f[2]),
                                GREEN, 1.0F));
                    }
                    if (!"0".equals(f[3])) {
                        l.add(new Line(Component.translatable("system.dusklegion.reward_cash", f[3]), GREEN, 1.0F));
                    }
                }
            }
            case SystemPacket.QUEST_ALL -> {
                // a = stat points, b = full days so far
                head = "system.dusklegion.head.quest_done";
                l.add(big(Component.translatable("system.dusklegion.quest_all"), GOLD));
                l.add(new Line(Component.translatable("system.dusklegion.reward_points", m.a()), GREEN, 1.0F));
                l.add(line("system.dusklegion.days_done", m.b()));
                life = 6000L;
            }
            case SystemPacket.GATE -> {
                // a = tier id; b = "halls,sides,recommended level,your level"
                String[] f = m.b().split(",");
                int halls = f.length > 0 ? Integer.parseInt(f[0]) : 0, sides = f.length > 1 ? Integer.parseInt(f[1]) : 0;
                int rec = f.length > 2 ? Integer.parseInt(f[2]) : 0, mine = f.length > 3 ? Integer.parseInt(f[3]) : 0;
                boolean under = mine < rec;
                head = under ? "system.dusklegion.head.warning" : "system.dusklegion.head.gate";
                warn = under;
                GateTier t = GateTier.byIndex(m.n());
                com.dusklegion.gate.GateType kind = f.length > 4 ? com.dusklegion.gate.GateType.byId(f[4]) : null;
                l.add(big(Component.translatable("system.dusklegion.gate_name", HunterRank.LETTERS[t.ordinal()],
                        kind == null ? Component.translatable("gate.dusklegion." + m.a()) : Component.translatable(kind.langKey())),
                        kind == null ? t.color : lighten(kind.fog)));
                l.add(line("system.dusklegion.gate_info", rec, halls, sides));
                if (kind != null) {
                    l.add(line("system.dusklegion.gate_master", kind.masterName));
                    if (kind.hazard != com.dusklegion.gate.GateType.Hazard.NONE) {
                        l.add(new Line(Component.translatable("hazard.dusklegion." + kind.hazard.name().toLowerCase(java.util.Locale.ROOT)), 0xFFE9C46A, 1.0F));
                    }
                }
                l.add(line("system.dusklegion.gate_hint"));
                if (under) {
                    l.add(new Line(Component.translatable("system.dusklegion.gate_under", mine), RED, 1.0F));
                }
                life = 6500L;
            }
            case SystemPacket.BOND -> {
                // a = bond id, n = its ordinal
                com.dusklegion.shadow.Bonds.Bond bond = com.dusklegion.shadow.Bonds.Bond.byId(m.a());
                head = "system.dusklegion.head.bond";
                l.add(line("system.dusklegion.bond_found"));
                l.add(big(Component.translatable("bond.dusklegion." + m.a()), 0xFFD27A));
                if (bond != null) {
                    Component pair = bond.b == null
                            ? Component.translatable("system.dusklegion.bond_pair_any", Component.translatable("calling.dusklegion." + bond.a.id))
                            : Component.translatable("system.dusklegion.bond_pair", Component.translatable("calling.dusklegion." + bond.a.id),
                            Component.translatable("calling.dusklegion." + bond.b.id));
                    l.add(new Line(pair, CYAN, 1.0F));
                }
                l.add(line("bond.dusklegion." + m.a() + ".desc"));
                life = 7000L;
            }
            case SystemPacket.HORDE -> {
                head = "system.dusklegion.head.warning";
                warn = true;
                l.add(line("system.dusklegion.horde"));
                l.add(big(Component.translatable("system.dusklegion.horde_big"), RED));
                l.add(line("system.dusklegion.horde_hint"));
                life = 6000L;
            }
            case SystemPacket.WARN -> {
                head = "system.dusklegion.head.warning";
                warn = true;
                l.add(new Line(Component.translatable(m.a(), m.b()), RED, 1.0F));
                life = 6000L;
            }
            case SystemPacket.RECORD -> {
                // a = gate kind id, b = "kinds cleared,kinds in all", n = tier
                head = "system.dusklegion.head.record";
                String[] f = m.b().split(",");
                com.dusklegion.gate.GateType kind = com.dusklegion.gate.GateType.byId(m.a());
                l.add(line("system.dusklegion.record"));
                l.add(big(kind == null ? Component.literal(m.a()) : Component.translatable(kind.langKey()),
                        kind == null ? GateTier.byIndex(m.n()).color : lighten(kind.fog)));
                if (f.length == 2) {
                    l.add(new Line(Component.translatable("system.dusklegion.record_count", f[0], f[1]), CYAN, 1.0F));
                }
                l.add(new Line(Component.translatable("system.dusklegion.record_bonus"), GREEN, 1.0F));
                life = 6000L;
            }
            case SystemPacket.GIFT -> {
                head = "system.dusklegion.head.notice";
                l.add(line("system.dusklegion.gift"));
                l.add(big(Component.translatable("item.dusklegion.return_shard"), CYAN));
                l.add(line("system.dusklegion.gift_hint"));
                life = 6000L;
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

    /** The day's quest as the server last sent it (null before the first), for the Legion screen's Quests tab. */
    static QuestPacket currentQuest() {
        return quest;
    }

    /** Ticks left on the current quest, counted down since it was sent. */
    static long questTicksLeft() {
        return quest == null ? 0L : Math.max(0L, quest.ticksLeft() - (net.minecraft.Util.getMillis() - questAt) / 50L);
    }

    public static void quest(QuestPacket m) {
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
        // long lines (a Bond Art's description) wrap to the screen instead of running off it
        int maxW = Math.max(160, Math.min(width - 60, 320));
        java.util.List<Line> lines = new java.util.ArrayList<>();
        for (Line l : w.lines) {
            if (font.width(l.text) * l.scale <= maxW) {
                lines.add(l);
                continue;
            }
            for (net.minecraft.network.chat.FormattedText part : font.getSplitter().splitLines(l.text, (int) (maxW / l.scale),
                    net.minecraft.network.chat.Style.EMPTY)) {
                lines.add(new Line(Component.literal(part.getString()), l.color, l.scale));
            }
        }
        int textW = 120;
        for (Line l : lines) {
            textW = Math.max(textW, (int) (font.width(l.text) * l.scale));
        }
        int pw = textW + 36;
        int ph = 26;
        for (Line l : lines) {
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
        for (Line l : lines) {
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

    static void outline(GuiGraphics g, int x0, int y0, int x1, int y1, int c) {
        g.fill(x0, y0, x1, y0 + 1, c);
        g.fill(x0, y1 - 1, x1, y1, c);
        g.fill(x0, y0, x0 + 1, y1, c);
        g.fill(x1 - 1, y0, x1, y1, c);
    }

    static int spacedWidth(Font font, String s) {
        int w = 0;
        for (int i = 0; i < s.length(); i++) {
            w += font.width(String.valueOf(s.charAt(i))) + 1;
        }
        return w;
    }

    static void spaced(GuiGraphics g, Font font, String s, int x, int y, int color) {
        for (int i = 0; i < s.length(); i++) {
            String ch = String.valueOf(s.charAt(i));
            g.drawString(font, ch, x, y, color, false);
            x += font.width(ch) + 1;
        }
    }
}
