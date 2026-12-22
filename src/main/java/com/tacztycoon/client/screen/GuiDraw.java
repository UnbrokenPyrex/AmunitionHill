package com.tacztycoon.client.screen;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.List;
import java.util.Locale;

/** The Tycoon look: gunmetal panels with brass trim, dark recessed slots, drawn with plain fills (no texture files). */
public final class GuiDraw {
    public static final int OUTLINE = 0xFF07080A;
    public static final int LIGHT = 0xFF4B535D;
    public static final int SHADOW = 0xFF121518;
    public static final int FACE = 0xFF262B31;
    public static final int FACE_TOP = 0xFF2E343B;
    public static final int FACE_BOTTOM = 0xFF1D2125;
    public static final int SLOT_DARK = 0xFF08090B;
    public static final int SLOT_FACE = 0xFF16191D;
    public static final int SLOT_HI = 0xFF434B54;
    public static final int BRASS = 0xFFC9A052;
    public static final int BRASS_DARK = 0xFF5E4A26;
    /** Text on a panel. */
    public static final int TEXT = 0xE9E2CF;
    public static final int TEXT_DIM = 0x9AA1A8;
    public static final int TITLE = 0xE8C277;
    public static final int GOOD = 0x7CE08A;
    public static final int BAD = 0xF08070;
    /** Fill for a hovered button or slot. */
    public static final int HOVER = 0xFF39414A;
    public static final int SELECTED = 0xFF3E5C35;

    private GuiDraw() {
    }

    public static void panel(GuiGraphics g, int x, int y, int w, int h) {
        // body: brushed gunmetal, a touch lighter at the top
        g.fillGradient(x + 1, y + 1, x + w - 1, y + h - 1, FACE_TOP, FACE_BOTTOM);
        for (int ly = y + 4; ly < y + h - 3; ly += 3) {
            g.fill(x + 3, ly, x + w - 3, ly + 1, 0x07FFFFFF);
        }
        // outline with clipped corners
        g.fill(x + 2, y, x + w - 2, y + 1, OUTLINE);
        g.fill(x + 2, y + h - 1, x + w - 2, y + h, OUTLINE);
        g.fill(x, y + 2, x + 1, y + h - 2, OUTLINE);
        g.fill(x + w - 1, y + 2, x + w, y + h - 2, OUTLINE);
        g.fill(x + 1, y + 1, x + 2, y + 2, OUTLINE);
        g.fill(x + w - 2, y + 1, x + w - 1, y + 2, OUTLINE);
        g.fill(x + 1, y + h - 2, x + 2, y + h - 1, OUTLINE);
        g.fill(x + w - 2, y + h - 2, x + w - 1, y + h - 1, OUTLINE);
        // bevel
        g.fill(x + 2, y + 1, x + w - 2, y + 2, LIGHT);
        g.fill(x + 1, y + 2, x + 2, y + h - 2, 0xFF3A4148);
        g.fill(x + 2, y + h - 2, x + w - 2, y + h - 1, SHADOW);
        g.fill(x + w - 2, y + 2, x + w - 1, y + h - 2, SHADOW);
        // brass trim along the top and bottom
        g.fill(x + 4, y + 3, x + w - 4, y + 4, BRASS);
        g.fill(x + 4, y + 4, x + w - 4, y + 5, BRASS_DARK);
        g.fill(x + 4, y + h - 4, x + w - 4, y + h - 3, BRASS_DARK);
        // rivets in the corners
        rivet(g, x + 3, y + 6);
        rivet(g, x + w - 6, y + 6);
        rivet(g, x + 3, y + h - 8);
        rivet(g, x + w - 6, y + h - 8);
    }

    private static void rivet(GuiGraphics g, int x, int y) {
        g.fill(x, y, x + 3, y + 3, 0xFF15181B);
        g.fill(x, y, x + 2, y + 2, 0xFF6E7781);
        g.fill(x, y, x + 1, y + 1, 0xFFA9B2BC);
    }

    public static void slot(GuiGraphics g, int x, int y) {
        inset(g, x, y, 18, 18, SLOT_FACE);
    }

    public static void inset(GuiGraphics g, int x, int y, int w, int h, int fill) {
        g.fill(x, y, x + w, y + h, fill);
        g.fill(x + 1, y + 1, x + w - 1, y + 2, 0x30000000);
        g.fill(x, y, x + w - 1, y + 1, SLOT_DARK);
        g.fill(x, y, x + 1, y + h - 1, SLOT_DARK);
        g.fill(x + 1, y + h - 1, x + w, y + h, SLOT_HI);
        g.fill(x + w - 1, y + 1, x + w, y + h, SLOT_HI);
    }

    /** A tab or small button face: dark, lighter when hovered, olive with a brass underline when chosen. */
    public static void tab(GuiGraphics g, int x, int y, int w, int h, boolean active, boolean hovered) {
        g.fill(x, y, x + w, y + h, OUTLINE);
        int top = active ? 0xFF4A5E3A : hovered ? 0xFF434B55 : 0xFF31373E;
        int bottom = active ? 0xFF33442A : hovered ? 0xFF353C44 : 0xFF262B31;
        g.fillGradient(x + 1, y + 1, x + w - 1, y + h - 1, top, bottom);
        g.fill(x + 1, y + 1, x + w - 1, y + 2, active ? 0xFF6C8456 : 0xFF4A525C);
        if (active) {
            g.fill(x + 1, y + h - 2, x + w - 1, y + h - 1, BRASS);
        }
    }

    /** A thin progress bar in a recessed track. */
    public static void bar(GuiGraphics g, int x, int y, int w, int h, float t, int from, int to) {
        inset(g, x, y, w, h, 0xFF101215);
        int fw = Math.round((w - 2) * Math.max(0.0F, Math.min(1.0F, t)));
        if (fw > 0) {
            g.fillGradient(x + 1, y + 1, x + 1 + fw, y + h - 1, from, to);
            g.fill(x + 1, y + 1, x + 1 + fw, y + 2, 0x40FFFFFF);
        }
    }

    /** A scrollbar: track and thumb. */
    public static void scrollbar(GuiGraphics g, int x, int y, int w, int h, int thumbY, int thumbH, boolean dragging) {
        g.fill(x, y, x + w, y + h, 0xFF101215);
        g.fill(x, thumbY, x + w, thumbY + thumbH, OUTLINE);
        g.fill(x + 1, thumbY + 1, x + w - 1, thumbY + thumbH - 1, dragging ? 0xFFD9B66A : 0xFF7A838D);
        g.fill(x + 1, thumbY + 1, x + w - 1, thumbY + 2, dragging ? 0xFFF2D795 : 0xFFA6AFB9);
    }

    /**
     * Draws text inside {@code maxW} pixels: shrinks it (down to 70%) if it is a little too long, then cuts it with
     * "..." if it still does not fit. Returns the width actually used.
     */
    public static int fit(GuiGraphics g, Font font, Component text, int x, int y, int maxW, int color, boolean shadow) {
        return fit(g, font, text.getString(), x, y, maxW, color, shadow, 1.0F);
    }

    public static int fit(GuiGraphics g, Font font, String text, int x, int y, int maxW, int color, boolean shadow) {
        return fit(g, font, text, x, y, maxW, color, shadow, 1.0F);
    }

    /** As {@link #fit} but starting from a smaller base scale (for small print). */
    public static int fit(GuiGraphics g, Font font, String text, int x, int y, int maxW, int color, boolean shadow, float baseScale) {
        if (maxW <= 0 || text.isEmpty()) {
            return 0;
        }
        int w = font.width(text);
        float scale = baseScale;
        if (w * scale > maxW) {
            scale = Math.max(0.7F * baseScale, maxW / (float) w);
        }
        String s = text;
        if (w * scale > maxW) {
            int room = (int) (maxW / scale) - font.width("...");
            s = font.plainSubstrByWidth(text, Math.max(0, room)) + "...";
        }
        if (scale == 1.0F) {
            g.drawString(font, s, x, y, color, shadow);
            return font.width(s);
        }
        g.pose().pushPose();
        // keep the text vertically centred on the line it would have used at full size
        g.pose().translate(x, y + (font.lineHeight - font.lineHeight * scale) / 2.0F, 0);
        g.pose().scale(scale, scale, 1.0F);
        g.drawString(font, s, 0, 0, color, shadow);
        g.pose().popPose();
        return Math.round(font.width(s) * scale);
    }

    /** Right-aligned variant of {@link #fit}: the text ends at {@code right}. */
    public static void fitRight(GuiGraphics g, Font font, String text, int right, int y, int maxW, int color, boolean shadow) {
        int w = font.width(text);
        float scale = w > maxW ? Math.max(0.7F, maxW / (float) w) : 1.0F;
        int used = Math.min(maxW, Math.round(w * scale));
        fit(g, font, text, right - used, y, maxW, color, shadow);
    }

    /**
     * Word-wraps text into {@code maxW} at {@code scale}, at most {@code maxLines} lines (the last one is cut with "...").
     * Returns the height used.
     */
    public static int wrap(GuiGraphics g, Font font, Component text, int x, int y, int maxW, int color, float scale, int maxLines) {
        List<FormattedCharSequence> lines = font.split(text, (int) (maxW / scale));
        int lh = Math.round((font.lineHeight + 1) * scale);
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(scale, scale, 1.0F);
        int n = Math.min(maxLines, lines.size());
        for (int i = 0; i < n; i++) {
            if (i == n - 1 && lines.size() > n) {
                StringBuilder sb = new StringBuilder();
                lines.get(i).accept((idx, style, cp) -> {
                    sb.appendCodePoint(cp);
                    return true;
                });
                String cut = font.plainSubstrByWidth(sb.toString(), (int) (maxW / scale) - font.width("...")) + "...";
                g.drawString(font, cut, 0, i * (font.lineHeight + 1), color, false);
            } else {
                g.drawString(font, lines.get(i), 0, i * (font.lineHeight + 1), color, false);
            }
        }
        g.pose().popPose();
        return n * lh;
    }

    /** Compact energy: 950 FE, 12.4k FE, 1.2M FE. */
    public static String fe(long fe) {
        if (fe < 10_000L) {
            return String.format(Locale.ROOT, "%,d FE", fe);
        }
        if (fe < 1_000_000L) {
            return String.format(Locale.ROOT, "%.1fk FE", fe / 1000.0);
        }
        return String.format(Locale.ROOT, "%.2fM FE", fe / 1_000_000.0);
    }

    /** Tiny padlock icon, 7x8. */
    public static void padlock(GuiGraphics g, int x, int y, int color) {
        g.fill(x + 1, y, x + 6, y + 1, color);
        g.fill(x + 1, y, x + 2, y + 4, color);
        g.fill(x + 5, y, x + 6, y + 4, color);
        g.fill(x, y + 3, x + 7, y + 8, color);
        g.fill(x + 3, y + 5, x + 4, y + 7, 0xFF000000);
    }
}
