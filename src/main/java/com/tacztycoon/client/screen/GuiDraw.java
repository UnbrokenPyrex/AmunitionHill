package com.tacztycoon.client.screen;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.List;
import java.util.Locale;

/** Vanilla-style panels and slots drawn with plain fills (no texture files needed). */
public final class GuiDraw {
    public static final int OUTLINE = 0xFF000000;
    public static final int LIGHT = 0xFFFFFFFF;
    public static final int SHADOW = 0xFF555555;
    public static final int FACE = 0xFFC6C6C6;
    public static final int SLOT_DARK = 0xFF373737;
    public static final int SLOT_FACE = 0xFF8B8B8B;

    private GuiDraw() {
    }

    public static void panel(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, FACE);
        g.fill(x + 2, y, x + w - 2, y + 1, OUTLINE);
        g.fill(x + 2, y + h - 1, x + w - 2, y + h, OUTLINE);
        g.fill(x, y + 2, x + 1, y + h - 2, OUTLINE);
        g.fill(x + w - 1, y + 2, x + w, y + h - 2, OUTLINE);
        g.fill(x + 1, y + 1, x + 2, y + 2, OUTLINE);
        g.fill(x + w - 2, y + 1, x + w - 1, y + 2, OUTLINE);
        g.fill(x + 1, y + h - 2, x + 2, y + h - 1, OUTLINE);
        g.fill(x + w - 2, y + h - 2, x + w - 1, y + h - 1, OUTLINE);
        g.fill(x + 2, y + 1, x + w - 3, y + 3, LIGHT);
        g.fill(x + 1, y + 2, x + 3, y + h - 3, LIGHT);
        g.fill(x + 3, y + h - 3, x + w - 2, y + h - 1, SHADOW);
        g.fill(x + w - 3, y + 3, x + w - 1, y + h - 2, SHADOW);
    }

    public static void slot(GuiGraphics g, int x, int y) {
        inset(g, x, y, 18, 18, SLOT_FACE);
    }

    public static void inset(GuiGraphics g, int x, int y, int w, int h, int fill) {
        g.fill(x, y, x + w, y + h, fill);
        g.fill(x, y, x + w - 1, y + 1, SLOT_DARK);
        g.fill(x, y, x + 1, y + h - 1, SLOT_DARK);
        g.fill(x + 1, y + h - 1, x + w, y + h, LIGHT);
        g.fill(x + w - 1, y + 1, x + w, y + h, LIGHT);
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
