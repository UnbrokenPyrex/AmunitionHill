package com.dusklegion.client;

import com.dusklegion.DuskLegion;
import com.dusklegion.gate.GateEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * A gate: a dark oval swirling one way, a glowing swirl turning the other, a ring of light round it in the gate's
 * colour, and a faint beam climbing from it so it can be found from afar. It grows open over its first moments.
 */
public class GateRenderer extends EntityRenderer<GateEntity> {
    private static final ResourceLocation SWIRL = DuskLegion.id("textures/entity/gate_swirl.png");
    private static final ResourceLocation RING = DuskLegion.id("textures/entity/gate_ring.png");
    private static final ResourceLocation BEAM = DuskLegion.id("textures/entity/gate_beam.png");
    private static final int BRIGHT = 0xF000F0;

    public GateRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        this.shadowRadius = 0.0F;
    }

    @Override
    public ResourceLocation getTextureLocation(GateEntity e) {
        return SWIRL;
    }

    @Override
    public void render(GateEntity e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
        int c = e.tier().color;
        float r = ((c >> 16) & 255) / 255.0F, g = ((c >> 8) & 255) / 255.0F, b = (c & 255) / 255.0F;
        float t = e.tickCount + pt;
        float open = Math.min(1.0F, t / 30.0F);
        open = 1.0F - (1.0F - open) * (1.0F - open);
        float pulse = 1.0F + 0.03F * (float) Math.sin(t * 0.12F);
        ps.pushPose();
        ps.translate(0.0D, 2.1D, 0.0D);
        ps.mulPose(Axis.YP.rotationDegrees(-e.getYRot()));
        ps.scale(open * pulse, open * pulse, open);
        // the dark well
        ps.pushPose();
        ps.scale(0.62F, 1.0F, 1.0F);
        ps.mulPose(Axis.ZP.rotationDegrees(t * 2.0F));
        quad(ps, buf.getBuffer(RenderType.entityTranslucent(SWIRL)), 4.2F, r * 0.18F, g * 0.18F, b * 0.22F, 0.96F);
        ps.popPose();
        // the glowing swirl, turning the other way
        ps.pushPose();
        ps.translate(0.0D, 0.0D, 0.01D);
        ps.scale(0.6F, 0.97F, 1.0F);
        ps.mulPose(Axis.ZP.rotationDegrees(-t * 3.5F));
        quad(ps, buf.getBuffer(RenderType.eyes(SWIRL)), 4.0F, r * 0.55F, g * 0.55F, b * 0.55F, 1.0F);
        ps.popPose();
        // the ring
        ps.pushPose();
        ps.translate(0.0D, 0.0D, 0.02D);
        ps.scale(0.64F, 1.0F, 1.0F);
        ps.mulPose(Axis.ZP.rotationDegrees(t * 0.8F));
        quad(ps, buf.getBuffer(RenderType.eyes(RING)), 4.5F, r, g, b, 1.0F);
        ps.popPose();
        ps.popPose();
        // a beam climbing from an open gate in the world (not the way-out gates inside)
        if (!e.isExit()) {
            VertexConsumer vc = buf.getBuffer(RenderType.eyes(BEAM));
            float fade = open * (e.isCleared() ? 0.25F : 0.55F);
            for (int k = 0; k < 2; k++) {
                ps.pushPose();
                ps.translate(0.0D, 4.0D, 0.0D);
                ps.mulPose(Axis.YP.rotationDegrees(k * 90.0F + t * 0.5F));
                beam(ps, vc, 1.1F, 44.0F, r * fade, g * fade, b * fade);
                ps.popPose();
            }
        }
        super.render(e, yaw, pt, ps, buf, light);
    }

    /** A square, both faces, centred on the origin in the XY plane. */
    private static void quad(PoseStack ps, VertexConsumer vc, float size, float r, float g, float b, float a) {
        Matrix4f m = ps.last().pose();
        Matrix3f n = ps.last().normal();
        float h = size / 2.0F;
        v(vc, m, n, -h, -h, 0, 1, r, g, b, a, 1);
        v(vc, m, n, h, -h, 1, 1, r, g, b, a, 1);
        v(vc, m, n, h, h, 1, 0, r, g, b, a, 1);
        v(vc, m, n, -h, h, 0, 0, r, g, b, a, 1);
        v(vc, m, n, -h, h, 0, 0, r, g, b, a, -1);
        v(vc, m, n, h, h, 1, 0, r, g, b, a, -1);
        v(vc, m, n, h, -h, 1, 1, r, g, b, a, -1);
        v(vc, m, n, -h, -h, 0, 1, r, g, b, a, -1);
    }

    private static void beam(PoseStack ps, VertexConsumer vc, float w, float hgt, float r, float g, float b) {
        Matrix4f m = ps.last().pose();
        Matrix3f n = ps.last().normal();
        float h = w / 2.0F;
        // texture: bright at the bottom of the image (v = 1) - laid so the beam fades as it climbs
        vb(vc, m, n, -h, 0, 0, 1, r, g, b);
        vb(vc, m, n, h, 0, 1, 1, r, g, b);
        vb(vc, m, n, h, hgt, 1, 0, r, g, b);
        vb(vc, m, n, -h, hgt, 0, 0, r, g, b);
        vb(vc, m, n, -h, hgt, 0, 0, r, g, b);
        vb(vc, m, n, h, hgt, 1, 0, r, g, b);
        vb(vc, m, n, h, 0, 1, 1, r, g, b);
        vb(vc, m, n, -h, 0, 0, 1, r, g, b);
    }

    private static void v(VertexConsumer vc, Matrix4f m, Matrix3f n, float x, float y, float u, float vv, float r, float g, float b, float a, int face) {
        vc.vertex(m, x, y, 0.0F).color(r, g, b, a).uv(u, vv).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(BRIGHT).normal(n, 0.0F, 0.0F, face)
                .endVertex();
    }

    private static void vb(VertexConsumer vc, Matrix4f m, Matrix3f n, float x, float y, float u, float vv, float r, float g, float b) {
        vc.vertex(m, x, y, 0.0F).color(r, g, b, 1.0F).uv(u, vv).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(BRIGHT).normal(n, 0.0F, 0.0F, 1.0F)
                .endVertex();
    }
}
