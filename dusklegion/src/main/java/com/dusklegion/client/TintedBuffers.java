package com.dusklegion.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;

/**
 * A buffer source that draws everything it is given in ash: colours pressed toward near-black with a cold ember cast,
 * so any creature (and whatever it holds or wears) reads as a shadow of itself while keeping its shape and texture.
 * {@code heat} (0..1) warms it toward glowing ember, for a shadow forming or an echo flaring.
 */
public final class TintedBuffers implements MultiBufferSource {
    private final MultiBufferSource inner;
    private final float heat;
    private final float pulse;

    public TintedBuffers(MultiBufferSource inner, float heat, float pulse) {
        this.inner = inner;
        this.heat = heat;
        this.pulse = pulse;
    }

    @Override
    public VertexConsumer getBuffer(RenderType type) {
        return new Tinted(inner.getBuffer(type), heat, pulse);
    }

    /** Maps a colour into the shadow palette. */
    static int[] shade(int r, int g, int b, float heat, float pulse) {
        float lum = (r * 0.3F + g * 0.59F + b * 0.11F) / 255.0F;
        // ash: the texture's light and dark survive faintly, on a dusk-violet black
        float base = 0.10F + lum * 0.30F + pulse * 0.05F;
        float sr = base * 0.92F, sg = base * 0.86F, sb = base * 1.12F;
        // heat: toward ember orange
        float er = 1.0F, eg = 0.45F + lum * 0.25F, eb = 0.12F;
        float fr = sr + (er - sr) * heat, fg = sg + (eg - sg) * heat, fb = sb + (eb - sb) * heat;
        return new int[]{clamp(fr), clamp(fg), clamp(fb)};
    }

    private static int clamp(float f) {
        return Math.max(0, Math.min(255, Math.round(f * 255.0F)));
    }

    private static final class Tinted implements VertexConsumer {
        private final VertexConsumer d;
        private final float heat;
        private final float pulse;

        Tinted(VertexConsumer d, float heat, float pulse) {
            this.d = d;
            this.heat = heat;
            this.pulse = pulse;
        }

        @Override
        public VertexConsumer vertex(double x, double y, double z) {
            d.vertex(x, y, z);
            return this;
        }

        @Override
        public VertexConsumer color(int r, int g, int b, int a) {
            int[] c = shade(r, g, b, heat, pulse);
            d.color(c[0], c[1], c[2], a);
            return this;
        }

        @Override
        public VertexConsumer uv(float u, float v) {
            d.uv(u, v);
            return this;
        }

        @Override
        public VertexConsumer overlayCoords(int u, int v) {
            d.overlayCoords(u, v);
            return this;
        }

        @Override
        public VertexConsumer uv2(int u, int v) {
            // a shadow is lit by nothing but itself: a dim, steady light whatever the hour
            d.uv2(Math.max(u, 0x60), Math.max(v, 0x60));
            return this;
        }

        @Override
        public VertexConsumer normal(float x, float y, float z) {
            d.normal(x, y, z);
            return this;
        }

        @Override
        public void endVertex() {
            d.endVertex();
        }

        @Override
        public void vertex(float x, float y, float z, float red, float green, float blue, float alpha, float u, float v, int overlay,
                           int light, float nx, float ny, float nz) {
            int[] c = shade((int) (red * 255.0F), (int) (green * 255.0F), (int) (blue * 255.0F), heat, pulse);
            int lu = Math.max(light & 0xFFFF, 0x60), lv = Math.max(light >> 16 & 0xFFFF, 0x60);
            d.vertex(x, y, z, c[0] / 255.0F, c[1] / 255.0F, c[2] / 255.0F, alpha, u, v, overlay, lu | lv << 16, nx, ny, nz);
        }

        @Override
        public void defaultColor(int r, int g, int b, int a) {
            int[] c = shade(r, g, b, heat, pulse);
            d.defaultColor(c[0], c[1], c[2], a);
        }

        @Override
        public void unsetDefaultColor() {
            d.unsetDefaultColor();
        }
    }
}
