package com.dusklegion.client;

import com.dusklegion.DuskLegion;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

/** Drawing for the Dusk Legion look: ash-black panels with a bronze edge, ember and dusk bars, rings and emblems. */
public final class GuiDraw {
    public static final ResourceLocation PANEL = DuskLegion.id("textures/gui/panel.png");
    public static final ResourceLocation ATLAS = DuskLegion.id("textures/gui/atlas.png");
    public static final int EMBER = 0xFFE9873A;
    public static final int EMBER_HOT = 0xFFFFC46B;
    public static final int DUSK = 0xFF8C7BE8;
    public static final int BRONZE = 0xFFB08A5A;
    public static final int BRONZE_DIM = 0xFF5E4A35;
    public static final int ASH = 0xFF18151B;
    public static final int TEXT = 0xFFEDE3D6;
    public static final int TEXT_DIM = 0xFF9C9087;

    private GuiDraw() {
    }

    /** The panel: a 9-slice of the 64x64 panel texture (16 px corners). */
    public static void panel(GuiGraphics g, int x, int y, int w, int h) {
        int c = 16;
        g.blit(PANEL, x, y, 0, 0, c, c, 64, 64);
        g.blit(PANEL, x + w - c, y, 48, 0, c, c, 64, 64);
        g.blit(PANEL, x, y + h - c, 0, 48, c, c, 64, 64);
        g.blit(PANEL, x + w - c, y + h - c, 48, 48, c, c, 64, 64);
        g.blit(PANEL, x + c, y, w - 2 * c, c, 16, 0, 32, c, 64, 64);
        g.blit(PANEL, x + c, y + h - c, w - 2 * c, c, 16, 48, 32, c, 64, 64);
        g.blit(PANEL, x, y + c, c, h - 2 * c, 0, 16, c, 32, 64, 64);
        g.blit(PANEL, x + w - c, y + c, c, h - 2 * c, 48, 16, c, 32, 64, 64);
        g.blit(PANEL, x + c, y + c, w - 2 * c, h - 2 * c, 16, 16, 32, 32, 64, 64);
    }

    /** An inset well: darker, with a thin bronze rim. */
    public static void well(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h, 0xC0100D12);
        g.fill(x, y, x + w, y + 1, 0x66000000);
        g.fill(x, y + h - 1, x + w, y + h, 0x40B08A5A);
        g.fill(x, y, x + 1, y + h, 0x66000000);
        g.fill(x + w - 1, y, x + w, y + h, 0x40B08A5A);
    }

    /** A bar with a dark track, a two-tone fill and a bright leading edge. */
    public static void bar(GuiGraphics g, int x, int y, int w, int h, float frac, int c1, int c2) {
        frac = Mth.clamp(frac, 0.0F, 1.0F);
        g.fill(x - 1, y - 1, x + w + 1, y + h + 1, 0xE0050406);
        g.fill(x, y, x + w, y + h, 0xFF221D26);
        int fw = Math.round(w * frac);
        if (fw > 0) {
            g.fillGradient(x, y, x + fw, y + h, c2, c1);
            g.fill(x, y, x + fw, y + 1, 0x40FFFFFF);
            g.fill(x + fw - 1, y, x + fw, y + h, 0xC0FFF2D0);
        }
    }

    /** Text with a soft dark shadow, centred. */
    public static void centered(GuiGraphics g, Font font, Component text, int cx, int y, int color) {
        g.drawString(font, text, cx - font.width(text) / 2, y, color, true);
    }

    /** A ring arc (a crescent of the progress ring round the crosshair), from angle a0 to a1 in degrees clockwise from the top. */
    public static void arc(GuiGraphics g, float cx, float cy, float r0, float r1, float a0, float a1, int argb) {
        if (a1 <= a0) {
            return;
        }
        Matrix4f m = g.pose().last().pose();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        BufferBuilder bb = Tesselator.getInstance().getBuilder();
        bb.begin(VertexFormat.Mode.TRIANGLE_STRIP, DefaultVertexFormat.POSITION_COLOR);
        int a = argb >>> 24, r = argb >> 16 & 255, gr = argb >> 8 & 255, b = argb & 255;
        int n = Math.max(2, (int) ((a1 - a0) / 6.0F));
        for (int i = 0; i <= n; i++) {
            float ang = (a0 + (a1 - a0) * i / n) * Mth.DEG_TO_RAD;
            float s = Mth.sin(ang), c = Mth.cos(ang);
            bb.vertex(m, cx + s * r0, cy - c * r0, 0.0F).color(r, gr, b, a).endVertex();
            bb.vertex(m, cx + s * r1, cy - c * r1, 0.0F).color(r, gr, b, a).endVertex();
        }
        BufferUploader.drawWithShader(bb.end());
        RenderSystem.enableCull();
    }

    /** A small diamond (rank pip, list bullet). */
    public static void diamond(GuiGraphics g, float cx, float cy, float r, int argb) {
        Matrix4f m = g.pose().last().pose();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        BufferBuilder bb = Tesselator.getInstance().getBuilder();
        bb.begin(VertexFormat.Mode.TRIANGLE_FAN, DefaultVertexFormat.POSITION_COLOR);
        int a = argb >>> 24, rr = argb >> 16 & 255, gg = argb >> 8 & 255, b = argb & 255;
        bb.vertex(m, cx, cy, 0.0F).color(rr, gg, b, a).endVertex();
        bb.vertex(m, cx, cy - r, 0.0F).color(rr, gg, b, a).endVertex();
        bb.vertex(m, cx + r, cy, 0.0F).color(rr, gg, b, a).endVertex();
        bb.vertex(m, cx, cy + r, 0.0F).color(rr, gg, b, a).endVertex();
        bb.vertex(m, cx - r, cy, 0.0F).color(rr, gg, b, a).endVertex();
        bb.vertex(m, cx, cy - r, 0.0F).color(rr, gg, b, a).endVertex();
        BufferUploader.drawWithShader(bb.end());
        RenderSystem.enableCull();
    }

    /** One of the atlas icons (16x16 cells): stats 0-4, then emblem pieces. */
    /** A square slot: dark well with a bronze bevel (ember when lit). */
    public static void slot(GuiGraphics g, int x, int y, int size, boolean lit) {
        g.fill(x, y, x + size, y + size, 0xFF0A080B);
        g.fill(x + 1, y + 1, x + size - 1, y + 2, lit ? EMBER : 0xFF8A6C47);
        g.fill(x + 1, y + 1, x + 2, y + size - 1, lit ? EMBER : 0xFF7A5E3E);
        g.fill(x + 1, y + size - 2, x + size - 1, y + size - 1, 0xFF3A2C20);
        g.fill(x + size - 2, y + 1, x + size - 1, y + size - 1, 0xFF3A2C20);
        g.fill(x + 2, y + 2, x + size - 2, y + size - 2, 0xFF15121A);
    }

    public static void icon(GuiGraphics g, int index, int x, int y, int size) {
        int u = (index % 8) * 32, v = (index / 8) * 32;
        g.blit(ATLAS, x, y, size, size, u, v, 32, 32, 256, 256);
    }

    /** The level emblem: a bronze-ringed ember hexagon (atlas cell 8, 64x64 art) with the level inside. */
    public static void emblem(GuiGraphics g, Font font, int x, int y, int size, int level, float glow) {
        g.blit(ATLAS, x, y, size, size, 0, 64, 64, 64, 256, 256);
        if (glow > 0.0F) {
            RenderSystem.enableBlend();
            g.setColor(1.0F, 1.0F, 1.0F, glow);
            g.blit(ATLAS, x, y, size, size, 64, 64, 64, 64, 256, 256);
            g.setColor(1.0F, 1.0F, 1.0F, 1.0F);
        }
        String s = String.valueOf(level);
        float scale = size >= 40 ? 2.0F : 1.0F;
        g.pose().pushPose();
        g.pose().translate(x + size / 2.0F, y + size / 2.0F - 4.0F * scale + 0.5F, 0.0F);
        g.pose().scale(scale, scale, 1.0F);
        g.drawString(font, s, -font.width(s) / 2, 0, 0xFFFFE6C2, true);
        g.pose().popPose();
    }
}
